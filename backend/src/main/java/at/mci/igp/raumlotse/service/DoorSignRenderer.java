package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.dto.DoorSignResponse;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.awt.image.WritableRaster;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Draws the door sign (feature 026) as an 800×480 PNG with four gray levels for the TRMNL OG. Layout, text fitting
 * and strings follow {@code specs/026-trmnl-display-token/contracts/door-sign-layout.md}. The image contains no
 * clock, date or "Stand" text, so identical content gives identical bytes.
 */
@Component
public class DoorSignRenderer {

    public static final int WIDTH = 800;
    public static final int HEIGHT = 480;
    public static final int MAX_BYTES = 90_000;

    // Layout (px)
    static final int STRIP_W = 120;
    public static final int CONTENT_X0 = 144;
    public static final int CONTENT_X1 = 656;
    static final int HEADER_Y = 18;
    static final int TITLE_Y = 64;
    static final int TITLE_H = 132;
    static final int QR_BOX = 132;
    static final int NOW_Y = 208;
    static final int NEXT_Y = 356;
    public static final int STRIP_Y = 408;
    public static final int STRIP_H = 32;

    private static final int[] LEVELS = {0, 85, 170, 255};
    private static final int[] ROOM_SIZES = {64, 56, 48, 40};
    private static final int ROOM_WRAP_SIZE = 36;
    private static final int[] EVENT_SIZES = {36, 32, 28};
    private static final int EVENT_WRAP_SIZE = 28;

    public record Fit(int size, List<String> lines) {}

    public record QrPlan(int modules, int modulePixels, int quietModules) {}

    private final ZoneId zone;
    private final Font atkinson;
    private final Font atkinsonBold;
    private final Font literata;
    private final Font mono;
    private final Font monoMedium;

    @org.springframework.beans.factory.annotation.Autowired
    public DoorSignRenderer(@Value("${display.zone:Europe/Berlin}") String zone) {
        this(ZoneId.of(zone));
    }

    DoorSignRenderer(ZoneId zone) {
        System.setProperty("java.awt.headless", "true");
        this.zone = zone;
        this.atkinson = load("AtkinsonHyperlegible-Regular");
        this.atkinsonBold = load("AtkinsonHyperlegible-Bold");
        this.literata = load("Literata-Bold");
        this.mono = load("IBMPlexMono-Regular");
        this.monoMedium = load("IBMPlexMono-Medium");
    }

    private static Font load(String name) {
        try (InputStream in = DoorSignRenderer.class.getResourceAsStream("/fonts/" + name + ".ttf")) {
            if (in == null) throw new IllegalStateException("Schrift fehlt: " + name);
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException | FontFormatException e) {
            throw new IllegalStateException("Schrift nicht lesbar: " + name, e);
        }
    }

    // ------------------------------------------------------------------ public API

    public byte[] render(DoorSignResponse sign, Instant now) {
        BufferedImage image = canvas();
        Graphics2D g = graphics(image);
        drawNeighborStrip(g, sign.neighbors() == null ? null : sign.neighbors().left(), 0, true);
        drawNeighborStrip(g, sign.neighbors() == null ? null : sign.neighbors().right(), WIDTH - STRIP_W, false);
        drawHeader(g, sign);
        drawTitleRow(g, sign);
        drawNow(g, sign);
        drawNext(g, sign, now);
        drawDayStrip(g, sign);
        g.dispose();
        return encode(image);
    }

    /** Screen of a device that is registered but not yet paired with a room. */
    public byte[] renderSetup(String friendlyId) {
        BufferedImage image = canvas();
        Graphics2D g = graphics(image);
        center(g, "Raumlotse", literata.deriveFont(Font.BOLD, 64f), 120);
        center(g, "Dieses Display ist noch keinem Raum zugeordnet.", atkinson.deriveFont(26f), 190);
        center(g, "Kennung", atkinsonBold.deriveFont(24f), 250);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(4));
        g.drawRect(WIDTH / 2 - 190, 270, 380, 100);
        center(g, friendlyId, monoMedium.deriveFont(72f), 350);
        center(g, "Bitte im Admin-Bereich unter „Displays“ einem Raum zuordnen.", atkinson.deriveFont(22f), 430);
        g.dispose();
        return encode(image);
    }

    /** Screen of a paired device whose room has no valid display token any more. */
    public byte[] renderUnauthorized() {
        BufferedImage image = canvas();
        Graphics2D g = graphics(image);
        center(g, "Raumlotse", literata.deriveFont(Font.BOLD, 64f), 140);
        center(g, "Nicht autorisiert", atkinsonBold.deriveFont(44f), 240);
        center(g, "Der Zugang dieses Displays wurde widerrufen.", atkinson.deriveFont(26f), 300);
        center(g, "Bitte den Raum im Admin-Bereich neu zuordnen.", atkinson.deriveFont(22f), 350);
        g.dispose();
        return encode(image);
    }

    // ------------------------------------------------------------------ text fitting

    /** Room name: shrinks stepwise on one line, then wraps into at most two lines, then ends with an ellipsis. */
    public Fit fitTitle(String text, int width) {
        return fit(text, literata, ROOM_SIZES, ROOM_WRAP_SIZE, 2, width);
    }

    /** Event title: shrinks stepwise on one line, then wraps into at most two lines, then ends with an ellipsis. */
    public Fit fitEventTitle(String text, int width) {
        return fit(text, atkinsonBold, EVENT_SIZES, EVENT_WRAP_SIZE, 2, width);
    }

    private Fit fit(String text, Font base, int[] sizes, int wrapSize, int maxLines, int width) {
        for (int size : sizes) {
            if (widthOf(text, base.deriveFont((float) size)) <= width) {
                return new Fit(size, List.of(text));
            }
        }
        Font font = base.deriveFont((float) wrapSize);
        return new Fit(wrapSize, wrap(text, font, width, maxLines));
    }

    private static FontMetrics metrics(Font font) {
        BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = scratch.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        FontMetrics m = g.getFontMetrics(font);
        g.dispose();
        return m;
    }

    private static int widthOf(String text, Font font) {
        return metrics(font).stringWidth(text);
    }

    static List<String> wrap(String text, Font font, int width, int maxLines) {
        FontMetrics m = metrics(font);
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        List<String> words = new ArrayList<>();
        for (String word : text.trim().split("\\s+")) {
            // A single word wider than the line is cut by characters.
            while (m.stringWidth(word) > width) {
                int cut = word.length() - 1;
                while (cut > 1 && m.stringWidth(word.substring(0, cut)) > width) cut--;
                words.add(word.substring(0, cut));
                word = word.substring(cut);
            }
            words.add(word);
        }
        for (String word : words) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (m.stringWidth(candidate) <= width) {
                line = new StringBuilder(candidate);
            } else {
                lines.add(line.toString());
                line = new StringBuilder(word);
            }
        }
        if (!line.isEmpty()) lines.add(line.toString());
        if (lines.size() <= maxLines) return lines;
        String last = String.join(" ", lines.subList(maxLines - 1, lines.size()));
        List<String> result = new ArrayList<>(lines.subList(0, maxLines - 1));
        result.add(ellipsize(last, font, width));
        return result;
    }

    static String ellipsize(String text, Font font, int width) {
        FontMetrics m = metrics(font);
        if (m.stringWidth(text) <= width && !text.isEmpty()) {
            return text.endsWith("…") ? text : text.length() > 0 && m.stringWidth(text + "…") <= width ? text + "…" : trim(text, m, width);
        }
        return trim(text, m, width);
    }

    private static String trim(String text, FontMetrics m, int width) {
        String t = text;
        while (!t.isEmpty() && m.stringWidth(t.stripTrailing() + "…") > width) {
            t = t.substring(0, t.length() - 1);
        }
        return t.stripTrailing() + "…";
    }

    // ------------------------------------------------------------------ QR

    /** Module size and quiet zone of the QR code in its {@value #QR_BOX} px box; at least 4 px per module. */
    public static QrPlan qrPlan(String link) {
        BitMatrix matrix = qrMatrix(link);
        int modules = matrix.getWidth();
        int quiet = 2;
        int px = QR_BOX / (modules + 2 * quiet);
        return new QrPlan(modules, px, quiet);
    }

    private static BitMatrix qrMatrix(String link) {
        try {
            for (ErrorCorrectionLevel level : new ErrorCorrectionLevel[] {ErrorCorrectionLevel.M, ErrorCorrectionLevel.L}) {
                Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
                hints.put(EncodeHintType.MARGIN, 0);
                hints.put(EncodeHintType.ERROR_CORRECTION, level);
                hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
                BitMatrix matrix = new QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, 0, 0, hints);
                if (matrix.getWidth() <= 29 || level == ErrorCorrectionLevel.L) return matrix;
            }
            throw new IllegalStateException();
        } catch (WriterException e) {
            throw new IllegalArgumentException("Link passt nicht in einen QR-Code: " + link, e);
        }
    }

    private void drawQr(Graphics2D g, String link, int x, int y) {
        BitMatrix matrix = qrMatrix(link);
        QrPlan plan = qrPlan(link);
        int px = Math.max(plan.modulePixels(), 1);
        int size = (matrix.getWidth() + 2 * plan.quietModules()) * px;
        int originX = x + QR_BOX - size;
        g.setColor(Color.WHITE);
        g.fillRect(originX, y, size, size);
        g.setColor(Color.BLACK);
        for (int my = 0; my < matrix.getHeight(); my++) {
            for (int mx = 0; mx < matrix.getWidth(); mx++) {
                if (matrix.get(mx, my)) {
                    g.fillRect(originX + (mx + plan.quietModules()) * px, y + (my + plan.quietModules()) * px, px, px);
                }
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    private static BufferedImage canvas() {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.dispose();
        return image;
    }

    private static Graphics2D graphics(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(Color.BLACK);
        return g;
    }

    private void center(Graphics2D g, String text, Font font, int baseline) {
        g.setFont(font);
        g.setColor(Color.BLACK);
        int w = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (WIDTH - w) / 2, baseline);
    }

    private void text(Graphics2D g, String text, Font font, int x, int baseline) {
        g.setFont(font);
        g.setColor(Color.BLACK);
        g.drawString(text, x, baseline);
    }

    private String oneLine(String text, Font font, int width) {
        return widthOf(text, font) <= width ? text : trim(text, metrics(font), width);
    }

    private void drawHeader(Graphics2D g, DoorSignResponse sign) {
        Font font = atkinsonBold.deriveFont(20f);
        text(g, oneLine(sign.house() + " · " + sign.floor(), font, CONTENT_X1 - CONTENT_X0), font, CONTENT_X0, HEADER_Y + 18);
        g.setStroke(new BasicStroke(2));
        g.drawLine(CONTENT_X0, 52, CONTENT_X1, 52);
    }

    private void drawTitleRow(Graphics2D g, DoorSignResponse sign) {
        drawQr(g, sign.checkInUrl(), CONTENT_X1 - QR_BOX, TITLE_Y);
        int width = CONTENT_X1 - QR_BOX - 16 - CONTENT_X0;
        Fit fit = fitTitle(sign.room().name(), width);
        Font font = literata.deriveFont((float) fit.size());
        FontMetrics m = metrics(font);
        int lineHeight = (int) Math.round(fit.size() * 1.15);
        int blockHeight = lineHeight * fit.lines().size();
        int top = TITLE_Y + (TITLE_H - blockHeight) / 2;
        for (int i = 0; i < fit.lines().size(); i++) {
            text(g, fit.lines().get(i), font, CONTENT_X0, top + i * lineHeight + m.getAscent());
        }
    }

    private String time(Instant instant) {
        return DateTimeFormatter.ofPattern("HH:mm").format(instant.atZone(zone));
    }

    private void drawNow(Graphics2D g, DoorSignResponse sign) {
        int width = CONTENT_X1 - CONTENT_X0;
        g.setColor(Color.BLACK);
        g.fillRect(CONTENT_X0, NOW_Y, 92, 28);
        g.setColor(Color.WHITE);
        g.setFont(atkinsonBold.deriveFont(18f));
        g.drawString("JETZT", CONTENT_X0 + 12, NOW_Y + 21);
        g.setColor(Color.BLACK);
        var current = sign.current();
        if (current == null) {
            text(g, "Frei", atkinsonBold.deriveFont(44f), CONTENT_X0, NOW_Y + 82);
            return;
        }
        Font timeFont = monoMedium.deriveFont(24f);
        text(g, time(current.start()) + "–" + time(current.end()), timeFont, CONTENT_X0 + 108, NOW_Y + 23);
        String title = current.title() == null ? "Belegt" : current.title();
        Fit fit = fitEventTitle(title, width);
        Font font = atkinsonBold.deriveFont((float) fit.size());
        int lineHeight = (int) Math.round(fit.size() * 1.2);
        for (int i = 0; i < fit.lines().size(); i++) {
            text(g, fit.lines().get(i), font, CONTENT_X0, NOW_Y + 66 + i * lineHeight);
        }
    }

    private void drawNext(Graphics2D g, DoorSignResponse sign, Instant now) {
        g.setStroke(new BasicStroke(2));
        g.setColor(Color.BLACK);
        g.drawLine(CONTENT_X0, NEXT_Y - 10, CONTENT_X1, NEXT_Y - 10);
        Font label = atkinsonBold.deriveFont(20f);
        Font body = atkinson.deriveFont(22f);
        text(g, "Danach", label, CONTENT_X0, NEXT_Y + 22);
        int x = CONTENT_X0 + 92;
        var next = sign.next();
        if (next == null) {
            text(g, "keine weitere Buchung", body, x, NEXT_Y + 22);
            return;
        }
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate day = next.start().atZone(zone).toLocalDate();
        String when = (day.equals(today) ? "" : day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.GERMAN) + " ")
                + time(next.start());
        Font timeFont = monoMedium.deriveFont(20f);
        text(g, when, timeFont, x, NEXT_Y + 22);
        int titleX = x + widthOf(when, timeFont) + 14;
        String title = next.title() == null ? "Belegt" : next.title();
        text(g, oneLine(title, body, CONTENT_X1 - titleX), body, titleX, NEXT_Y + 22);
    }

    private void drawDayStrip(Graphics2D g, DoorSignResponse sign) {
        int x0 = CONTENT_X0;
        int width = CONTENT_X1 - CONTENT_X0;
        Instant start = dayInstant(sign, 8);
        Instant end = dayInstant(sign, 20);
        long total = end.getEpochSecond() - start.getEpochSecond();
        // busy periods: diagonal hatching
        var oldClip = g.getClip();
        for (var busy : sign.day()) {
            int bx0 = x0 + (int) Math.round((double) (busy.start().getEpochSecond() - start.getEpochSecond()) / total * width);
            int bx1 = x0 + (int) Math.round((double) (busy.end().getEpochSecond() - start.getEpochSecond()) / total * width);
            bx0 = Math.max(x0, bx0);
            bx1 = Math.min(x0 + width, bx1);
            if (bx1 <= bx0) continue;
            g.setClip(bx0, STRIP_Y, bx1 - bx0, STRIP_H);
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(3));
            for (int d = -STRIP_H; d < bx1 - bx0 + STRIP_H; d += 8) {
                g.drawLine(bx0 + d, STRIP_Y + STRIP_H, bx0 + d + STRIP_H, STRIP_Y);
            }
        }
        g.setClip(oldClip);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(2));
        g.drawRect(x0, STRIP_Y, width, STRIP_H);
        Font tick = mono.deriveFont(14f);
        for (int hour = 8; hour <= 20; hour += 2) {
            int tx = x0 + (hour - 8) * width / 12;
            g.drawLine(tx, STRIP_Y + STRIP_H, tx, STRIP_Y + STRIP_H + 6);
            String label = String.format("%02d", hour);
            text(g, label, tick, tx - widthOf(label, tick) / 2, STRIP_Y + STRIP_H + 22);
        }
    }

    private Instant dayInstant(DoorSignResponse sign, int hour) {
        Instant anchor = sign.current() != null ? sign.current().start()
                : !sign.day().isEmpty() ? sign.day().get(0).start() : Instant.now();
        return anchor.atZone(zone).toLocalDate().atTime(hour, 0).atZone(zone).toInstant();
    }

    private void drawNeighborStrip(Graphics2D g, DoorSignResponse.Neighbor neighbor, int x0, boolean left) {
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(2));
        int lineX = left ? STRIP_W : WIDTH - STRIP_W;
        g.drawLine(lineX, 0, lineX, HEIGHT);
        int pad = 12;
        int w = STRIP_W - 2 * pad;
        int ax = x0 + pad;
        Polygon arrow = left
                ? new Polygon(new int[] {ax + 26, ax + 26, ax}, new int[] {20, 52, 36}, 3)
                : new Polygon(new int[] {ax, ax, ax + 26}, new int[] {20, 52, 36}, 3);
        g.setColor(Color.BLACK);
        if (neighbor == null) {
            g.drawPolygon(arrow);
            return;
        }
        g.fillPolygon(arrow);
        Font nameFont = atkinsonBold.deriveFont(20f);
        List<String> name = wrap(neighbor.name(), nameFont, w, 2);
        int y = 86;
        for (String line : name) {
            text(g, line, nameFont, ax, y);
            y += 24;
        }
        // status: free = empty box, reserved = hatched box, occupied = filled box with white text
        int by = y + 8;
        String label = switch (neighbor.status()) {
            case "OCCUPIED" -> "Belegt";
            case "RESERVED" -> "Reserviert";
            default -> "Frei";
        };
        Font statusFont = atkinsonBold.deriveFont(16f);
        int boxH = 30;
        if ("OCCUPIED".equals(neighbor.status())) {
            g.setColor(Color.BLACK);
            g.fillRect(ax, by, w, boxH);
            g.setColor(Color.WHITE);
        } else {
            g.setColor(Color.WHITE);
            g.fillRect(ax, by, w, boxH);
            if ("RESERVED".equals(neighbor.status())) {
                var clip = g.getClip();
                g.setClip(ax, by, w, boxH);
                g.setColor(Color.BLACK);
                g.setStroke(new BasicStroke(1));
                for (int d = -boxH; d < w + boxH; d += 7) g.drawLine(ax + d, by + boxH, ax + d + boxH, by);
                g.setClip(clip);
                g.setColor(Color.WHITE);
                g.fillRect(ax + 4, by + 5, widthOf(label, statusFont) + 8, boxH - 10);
            }
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(2));
            g.drawRect(ax, by, w, boxH);
        }
        g.setFont(statusFont);
        g.drawString(label, ax + ("RESERVED".equals(neighbor.status()) ? 8 : 6), by + 21);
        g.setColor(Color.BLACK);
        if (neighbor.eventTitle() != null) {
            Font titleFont = atkinson.deriveFont(16f);
            List<String> lines = wrap(neighbor.eventTitle(), titleFont, w, 7);
            int ty = by + boxH + 26;
            for (String line : lines) {
                text(g, line, titleFont, ax, ty);
                ty += 20;
            }
        }
    }

    // ------------------------------------------------------------------ PNG

    private static byte[] encode(BufferedImage gray) {
        byte[] png = write(gray, 4);
        if (png.length <= MAX_BYTES) return png;
        return write(gray, 2);
    }

    private static byte[] write(BufferedImage gray, int levels) {
        int bits = levels == 2 ? 1 : 2;
        byte[] r = new byte[1 << bits];
        for (int i = 0; i < r.length; i++) r[i] = (byte) (levels == 2 ? (i == 0 ? 0 : 255) : LEVELS[i]);
        IndexColorModel model = new IndexColorModel(bits, r.length, r, r, r);
        BufferedImage out = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_BYTE_BINARY, model);
        WritableRaster raster = out.getRaster();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int v = gray.getRaster().getSample(x, y, 0);
                int index = levels == 2 ? (v < 128 ? 0 : 1) : nearest(v);
                raster.setSample(x, y, 0, index);
            }
        }
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            ImageIO.write(out, "png", bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("PNG konnte nicht geschrieben werden", e);
        }
    }

    private static int nearest(int value) {
        int best = 0;
        for (int i = 1; i < LEVELS.length; i++) {
            if (Math.abs(LEVELS[i] - value) < Math.abs(LEVELS[best] - value)) best = i;
        }
        return best;
    }
}
