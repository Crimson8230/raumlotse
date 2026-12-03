package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import at.mci.igp.raumlotse.dto.NeighborsResponse;
import at.mci.igp.raumlotse.service.RoutingService;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Feature 026: the three calls of the TRMNL firmware, the image endpoint, pairing by room and isolation of rooms. */
class TrmnlProtocolIntegrationTest extends MapIntegrationSupport {

    private static final AtomicInteger CLIENTS = new AtomicInteger(1);
    private static final AtomicInteger DEVICES = new AtomicInteger(1);

    @MockitoBean
    RoutingService routing;

    private String client;

    @BeforeEach
    void setUp() {
        client = "10.30.40." + CLIENTS.getAndIncrement();
        when(routing.neighbors(any())).thenAnswer(i -> new NeighborsResponse(i.getArgument(0), true, null, List.of()));
    }

    record Device(String id, String token, String friendlyId) {}

    private MockHttpServletRequestBuilder from(MockHttpServletRequestBuilder request) {
        return request.with(r -> {
            r.setRemoteAddr(client);
            return r;
        });
    }

    private Device register() throws Exception {
        String id = String.format("AA:BB:CC:00:00:%02X", DEVICES.getAndIncrement());
        String body = mvc.perform(from(get("/api/setup")).header("ID", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.friendly_id").value(org.hamcrest.Matchers.matchesPattern("[A-Z2-9]{6}")))
                .andExpect(jsonPath("$.api_key").isString())
                .andExpect(jsonPath("$.image_url").value(org.hamcrest.Matchers.startsWith("http://localhost:8080/api/display/image/")))
                .andReturn().getResponse().getContentAsString();
        return new Device(id, JsonPath.read(body, "$.api_key"), JsonPath.read(body, "$.friendly_id"));
    }

    private MockHttpServletRequestBuilder display(Device d) {
        return from(get("/api/display")).header("ID", d.id()).header("Access-Token", d.token()).header("Width", "800").header("Height", "480");
    }

    private String filename(Device d) throws Exception {
        String body = mvc.perform(display(d)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.filename");
    }

    private byte[] image(String filename) throws Exception {
        return mvc.perform(from(get("/api/display/image/" + filename)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn().getResponse().getContentAsByteArray();
    }

    private void pair(Device d, UUID room) throws Exception {
        mvc.perform(put("/api/admin/display-devices/" + d.friendlyId() + "/room").with(actor(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"roomId\":\"" + room + "\"}")).andExpect(status().isNoContent());
    }

    private void reservation(UUID room, String title) {
        var arrangements = db.queryForList("select id from seating_arrangement where room_id=?", UUID.class, room);
        UUID arrangement = arrangements.isEmpty() ? UUID.randomUUID() : arrangements.get(0);
        if (arrangements.isEmpty()) {
            db.update("insert into seating_arrangement(id,room_id,name,max_capacity) values (?,?,?,?)", arrangement, room, "Theater", 30);
        }
        var start = java.time.Instant.now().minusSeconds(600);
        db.update("""
                insert into reservation(id,room_id,seating_arrangement_id,start_time,end_time,status,expected_attendees,
                    reserved_for,created_by,event_title)
                values (?,?,?,?,?,'RESERVED',5,'Gast','Gast',?)""", UUID.randomUUID(), room, arrangement,
                java.sql.Timestamp.from(start), java.sql.Timestamp.from(start.plusSeconds(3600)), title);
    }

    @Test
    void setupNeedsADeviceId() throws Exception {
        mvc.perform(from(get("/api/setup"))).andExpect(status().isBadRequest());
        mvc.perform(from(get("/api/setup")).header("ID", "'; drop table")).andExpect(status().isBadRequest());
    }

    @Test
    void unpairedDeviceGetsTheSetupScreenWithTheProtocolFieldTypes() throws Exception {
        Device d = register();
        String body = mvc.perform(display(d)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(0))
                .andExpect(jsonPath("$.refresh_rate").value(900))
                .andReturn().getResponse().getContentAsString();
        assertThat((Object) JsonPath.read(body, "$.status")).isInstanceOf(Integer.class);
        assertThat((Object) JsonPath.read(body, "$.refresh_rate")).isInstanceOf(Integer.class);
        String filename = JsonPath.read(body, "$.filename");
        assertThat(filename).hasSizeLessThanOrEqualTo(31).endsWith(".png");
        assertThat((String) JsonPath.read(body, "$.image_url")).endsWith("/api/display/image/" + filename);
        byte[] png = image(filename);
        assertThat(png.length).isLessThanOrEqualTo(90_000);
        var decoded = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(decoded.getWidth()).isEqualTo(800);
        assertThat(decoded.getHeight()).isEqualTo(480);
    }

    @Test
    void wrongTokenAndUnknownDeviceGetTheSameAnswer() throws Exception {
        Device d = register();
        String wrong = mvc.perform(from(get("/api/display")).header("ID", d.id()).header("Access-Token", "falsch"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknown = mvc.perform(from(get("/api/display")).header("ID", "AA:BB:CC:FF:FF:FF").header("Access-Token", d.token()))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String missing = mvc.perform(from(get("/api/display"))).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(unknown).isEqualTo(wrong);
        assertThat(missing).isEqualTo(wrong);
    }

    @Test
    void pairedDeviceShowsItsRoomAndTheNameChangesOnlyWithTheContent() throws Exception {
        reservation(roomEg, "Statistik I");
        Device d = register();
        String setupName = filename(d);
        pair(d, roomEg);
        String first = filename(d);
        assertThat(first).isNotEqualTo(setupName);
        assertThat(filename(d)).isEqualTo(first);

        db.update("update reservation set event_title='Statistik II' where room_id=?", roomEg);
        String changed = filename(d);
        assertThat(changed).isNotEqualTo(first);
        assertThat(filename(d)).isEqualTo(changed);
        assertThat(image(changed).length).isLessThanOrEqualTo(90_000);
        assertThat(db.queryForObject("select count(*) from display_token where room_id=? and revoked_at is null", Integer.class, roomEg)).isEqualTo(1);
    }

    @Test
    void aDeviceOfRoomANeverGetsTheImageOfRoomB() throws Exception {
        reservation(roomEg, "Titel Raum EG");
        reservation(roomOg, "Titel Raum OG");
        Device a = register();
        Device b = register();
        pair(a, roomEg);
        pair(b, roomOg);
        String fa = filename(a);
        String fb = filename(b);
        assertThat(fa).isNotEqualTo(fb);
        assertThat(image(fa)).isNotEqualTo(image(fb));
        // Image URLs are unguessable: a made-up name is unknown.
        mvc.perform(from(get("/api/display/image/AAAAAAAAAAAAAAAAAAAAAAAA.png"))).andExpect(status().isNotFound());
    }

    @Test
    void revokingTheRoomsTokenShowsTheNotAuthorizedScreenAndRepairingRestoresTheRoom() throws Exception {
        reservation(roomEg, "Statistik I");
        Device d = register();
        pair(d, roomEg);
        String room = filename(d);
        mvc.perform(delete("/api/admin/rooms/" + roomEg + "/display-token").with(actor(admin)).with(csrf())).andExpect(status().isNoContent());
        String denied = filename(d);
        assertThat(denied).isNotEqualTo(room);
        pair(d, roomEg);
        assertThat(filename(d)).isEqualTo(room);
    }

    @Test
    void rotatingTheTokenKeepsPairedDevicesWorking() throws Exception {
        reservation(roomEg, "Statistik I");
        Device d = register();
        pair(d, roomEg);
        String before = filename(d);
        mvc.perform(put("/api/admin/rooms/" + roomEg + "/display-token").with(actor(admin)).with(csrf())).andExpect(status().isOk());
        assertThat(filename(d)).isEqualTo(before);
    }

    @Test
    void logsAreAcceptedBoundedAndNeedTheDeviceCredentials() throws Exception {
        Device d = register();
        mvc.perform(from(post("/api/log")).header("ID", d.id()).header("Access-Token", d.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"log\":\"" + "x".repeat(20_000) + "\"}"))
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("select length(last_log) from display_device where device_id=?", Integer.class, d.id())).isLessThanOrEqualTo(500);
        mvc.perform(from(post("/api/log")).header("ID", d.id()).header("Access-Token", "falsch").content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void telemetryHeadersAreStored() throws Exception {
        Device d = register();
        mvc.perform(display(d).header("Battery-Voltage", "3.97").header("RSSI", "-61").header("FW-Version", "1.6.9")).andExpect(status().isOk());
        var row = db.queryForMap("select battery_voltage, rssi, firmware_version from display_device where device_id=?", d.id());
        assertThat(((Number) row.get("battery_voltage")).doubleValue()).isEqualTo(3.97);
        assertThat(row.get("rssi")).isEqualTo(-61);
        assertThat(row.get("firmware_version")).isEqualTo("1.6.9");
    }

    @Test
    void protocolCallsAreRateLimitedPerClient() throws Exception {
        int limited = 0;
        for (int i = 0; i < 80; i++) {
            if (mvc.perform(from(get("/api/display")).header("ID", "AA:BB:CC:FF:FF:FF").header("Access-Token", "x" + i))
                    .andReturn().getResponse().getStatus() == 429) limited++;
        }
        assertThat(limited).isPositive();
    }
}
