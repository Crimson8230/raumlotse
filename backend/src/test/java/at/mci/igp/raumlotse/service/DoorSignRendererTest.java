package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;

import at.mci.igp.raumlotse.dto.DoorSignResponse;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.LuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class DoorSignRendererTest {

    private static final Instant NOW = Instant.parse("2026-12-03T09:00:00Z");
    private static final String LINK = "https://d111111abcdef8.cloudfront.net/api/c/AbCdEf";

    private final DoorSignRenderer renderer = new DoorSignRenderer(ZoneId.of("Europe/Berlin"));

    private DoorSignResponse sign(String roomName, String currentTitle, String nextTitle, boolean busyAll,
            DoorSignResponse.Neighbors neighbors) {
        var current = new DoorSignResponse.Event(currentTitle, Instant.parse("2026-12-03T08:30:00Z"), Instant.parse("2026-12-03T10:30:00Z"));
        var next = new DoorSignResponse.Next(nextTitle, Instant.parse("2026-12-03T12:00:00Z"));
        List<DoorSignResponse.Busy> day = busyAll
                ? List.of(new DoorSignResponse.Busy(Instant.parse("2026-12-03T07:00:00Z"), Instant.parse("2026-12-03T19:00:00Z")))
                : List.of(new DoorSignResponse.Busy(Instant.parse("2026-12-03T08:30:00Z"), Instant.parse("2026-12-03T10:30:00Z")));
        return new DoorSignResponse("Haus A", "2. OG", new DoorSignResponse.RoomRef(UUID.randomUUID(), roomName), current, next, day,
                neighbors, LINK, Instant.parse("2026-12-03T10:30:00Z"));
    }

    private static final DoorSignResponse.Neighbors NEIGHBORS = new DoorSignResponse.Neighbors(
            new DoorSignResponse.Neighbor("Raum 2.13", "AVAILABLE", null),
            new DoorSignResponse.Neighbor("Raum 2.15", "OCCUPIED", "Mathematik für Wirtschaftsinformatik, Vorlesung"));

    private BufferedImage decode(byte[] png) throws Exception {
        return ImageIO.read(new ByteArrayInputStream(png));
    }

    @Test
    void producesA_800x480PngWithAtMostFourGrayLevelsUnder90kB() throws Exception {
        byte[] png = renderer.render(sign("Raum 2.14", "Statistik I, Übung", "Seminar B", false, NEIGHBORS), NOW);
        assertThat(png.length).isLessThanOrEqualTo(90_000);
        BufferedImage image = decode(png);
        assertThat(image.getWidth()).isEqualTo(800);
        assertThat(image.getHeight()).isEqualTo(480);
        Set<Integer> levels = new HashSet<>();
        for (int y = 0; y < 480; y++) for (int x = 0; x < 800; x++) levels.add(image.getRGB(x, y) & 0xFF);
        assertThat(levels.size()).isLessThanOrEqualTo(4);
        for (int level : levels) assertThat(level).isIn(0, 85, 170, 255);
    }

    @Test
    void worstCaseStaysUnderTheLimitAndFallsBackToTwoLevelsIfNeeded() throws Exception {
        String longTitle = "Sehr lange Veranstaltung mit vielen Wörtern ".repeat(5);
        byte[] png = renderer.render(sign("Raum mit einem sehr sehr langen Namen 2.14 Nordflügel", longTitle, longTitle, true,
                NEIGHBORS), NOW);
        assertThat(png.length).isLessThanOrEqualTo(90_000);
        assertThat(decode(png).getWidth()).isEqualTo(800);
    }

    @Test
    void qrCodeIsScannableWithAtLeastFourPixelsPerModule() throws Exception {
        var plan = DoorSignRenderer.qrPlan(LINK);
        assertThat(plan.modules()).isEqualTo(29);
        assertThat(plan.modulePixels()).isGreaterThanOrEqualTo(4);
        assertThat(plan.quietModules()).isGreaterThanOrEqualTo(2);

        BufferedImage image = decode(renderer.render(sign("Raum 2.14", "Statistik I", null, false, NEIGHBORS), NOW));
        LuminanceSource source = new RGBLuminanceSource(800, 480, image.getRGB(0, 0, 800, 480, null, 0, 800));
        var result = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source)));
        assertThat(result.getText()).isEqualTo(LINK);
    }

    @Test
    void qrStaysAtFourPixelsEvenForTheLongestShortLink() {
        assertThat(DoorSignRenderer.qrPlan("https://d111111abcdef8.cloudfront.net/api/c/AbCdEfXY").modulePixels()).isGreaterThanOrEqualTo(4);
    }

    @Test
    void titleShrinksStepwiseThenWrapsThenEndsWithEllipsis() {
        var shortFit = renderer.fitTitle("Raum 2.14", 364);
        assertThat(shortFit.lines()).containsExactly("Raum 2.14");
        int bigSize = shortFit.size();

        var mid = renderer.fitTitle("Raum 2.14 Nord", 364);
        assertThat(mid.lines()).hasSize(1);
        assertThat(mid.size()).isLessThan(bigSize);

        var wrapped = renderer.fitTitle("Seminarraum Informatik Nordflügel", 364);
        assertThat(wrapped.lines().size()).isBetween(1, 2);

        var cut = renderer.fitTitle("Seminarraum Informatik Nordflügel Erweiterungsbau mit sehr langem Namen Teil zwei", 364);
        assertThat(cut.lines()).hasSizeLessThanOrEqualTo(2);
        assertThat(cut.lines().get(cut.lines().size() - 1)).endsWith("…");
    }

    @Test
    void eventTitleFitsOrEndsWithEllipsis() {
        var fit = renderer.fitEventTitle("Mathematik für Wirtschaftsinformatik, Vorlesung und Übung im Wintersemester", 512);
        assertThat(fit.lines()).hasSizeLessThanOrEqualTo(2);
        assertThat(fit.lines().get(fit.lines().size() - 1)).endsWith("…");
        assertThat(renderer.fitEventTitle("Statistik I", 512).lines()).containsExactly("Statistik I");
    }

    @Test
    void busyPeriodsAreHatchedAndFreePeriodsAreNot() throws Exception {
        BufferedImage busy = decode(renderer.render(sign("Raum 2.14", "A", null, true, NEIGHBORS), NOW));
        BufferedImage free = decode(renderer.render(new DoorSignResponse("Haus A", "2. OG",
                new DoorSignResponse.RoomRef(UUID.randomUUID(), "Raum 2.14"), null, null, List.of(), NEIGHBORS, LINK, null), NOW));
        int stripY = DoorSignRenderer.STRIP_Y + DoorSignRenderer.STRIP_H / 2;
        int dark = 0, darkFree = 0;
        for (int x = DoorSignRenderer.CONTENT_X0 + 4; x < DoorSignRenderer.CONTENT_X1 - 4; x++) {
            if ((busy.getRGB(x, stripY) & 0xFF) < 128) dark++;
            if ((free.getRGB(x, stripY) & 0xFF) < 128) darkFree++;
        }
        assertThat(dark).isGreaterThan(40);
        assertThat(darkFree).isLessThan(10);
    }

    @Test
    void imageIsIdenticalForIdenticalContentAndIgnoresTheClock() throws Exception {
        var s = sign("Raum 2.14", "Statistik I", "Seminar B", false, NEIGHBORS);
        assertThat(renderer.render(s, NOW)).isEqualTo(renderer.render(s, NOW.plusSeconds(120)));
    }

    @Test
    void setupAndUnauthorizedScreensAreSmallPngs() throws Exception {
        byte[] setup = renderer.renderSetup("A1B2C3");
        byte[] denied = renderer.renderUnauthorized();
        for (byte[] png : List.of(setup, denied)) {
            assertThat(png.length).isLessThanOrEqualTo(90_000);
            assertThat(decode(png).getWidth()).isEqualTo(800);
        }
        assertThat(setup).isNotEqualTo(denied);
    }

    /** Not an assertion: with DOOR_SIGN_DUMP=<dir> the sample images are written there for a visual check. */
    @Test
    void dumpsSamplesForVisualReview() throws Exception {
        String dir = System.getenv("DOOR_SIGN_DUMP");
        if (dir == null) return;
        java.nio.file.Files.write(java.nio.file.Path.of(dir, "sign.png"),
                renderer.render(sign("Raum 2.14", "Statistik I, Übung", "Seminar B", false, NEIGHBORS), NOW));
        java.nio.file.Files.write(java.nio.file.Path.of(dir, "sign-long.png"),
                renderer.render(sign("Seminarraum Informatik Nordflügel", "Mathematik für Wirtschaftsinformatik, Vorlesung und Übung im Wintersemester",
                        "Seminar B", true, NEIGHBORS), NOW));
        java.nio.file.Files.write(java.nio.file.Path.of(dir, "setup.png"), renderer.renderSetup("A1B2C3"));
    }
}
