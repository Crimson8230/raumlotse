package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Feature 027: V23 only adds tables. The first test migrates a separate database with seeded map data from V22 to V23
 * and compares every existing map table before and after (FR-040, SC-011); the rest checks the new constraints.
 */
class FloorDisplayMigrationTest extends FloorDisplayIntegrationSupport {

    private static final List<String> TABLES = FloorDisplayIntegrationSupport.MAP_TABLES;

    @Test
    void migrationFromV22KeepsAllExistingMapDataUntouched() throws Exception {
        String dbName = "fd_migration_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = connect(POSTGRES.getJdbcUrl())) {
            admin.createStatement().execute("create database " + dbName);
        }
        String url = POSTGRES.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + dbName + "$1");
        Flyway upTo22 = Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").target("22").load();
        upTo22.migrate();

        try (Connection c = connect(url)) {
            seed(c);
            Map<String, String> before = fingerprint(c);
            assertThat(before.get("path_waypoint")).startsWith("4:");

            Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                    .locations("classpath:db/migration").target("23").load().migrate();

            assertThat(fingerprint(c)).isEqualTo(before);
            assertThat(count(c, "floor_display")).isZero();
        } finally {
            try (Connection admin = connect(POSTGRES.getJdbcUrl())) {
                admin.createStatement().execute("drop database " + dbName + " with (force)");
            }
        }
    }

    @Test
    void displayNameIsRequiredLimitedAndUniquePerFloorIgnoringCase() {
        UUID first = insertDisplay(floorEg, "Aufzugsflur");
        assertThat(first).isNotNull();
        assertThatThrownBy(() -> insertDisplay(floorEg, "AUFZUGSFLUR")).isInstanceOf(DataIntegrityViolationException.class);
        insertDisplay(floorOg, "Aufzugsflur");
        assertThatThrownBy(() -> insertDisplay(floorEg, "x".repeat(81))).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertDisplay(floorEg, "  ")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void tokenHashIsUniqueAndOnlyOneActiveTokenPerDisplay() {
        UUID d1 = insertDisplay(floorEg, "A");
        UUID d2 = insertDisplay(floorEg, "B");
        token(d1, "a".repeat(64), true);
        token(d1, "b".repeat(64), true);
        token(d1, "c".repeat(64), false);
        assertThatThrownBy(() -> token(d1, "d".repeat(64), false)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> token(d2, "c".repeat(64), false)).isInstanceOf(DataIntegrityViolationException.class);
        token(d2, "e".repeat(64), false);
    }

    @Test
    void placementIsUniquePerDisplayAndBoundedAndAttachmentNeedsPlacementAndSameMapWaypoint() throws Exception {
        UUID display = insertDisplay(floorEg, "A");
        assertThatThrownBy(() -> placement(display, mapEg, 1.2, 0.5)).isInstanceOf(DataIntegrityViolationException.class);
        UUID wp = waypoint(mapEg, 0.5, 0.5);
        // attachment without a placement is rejected
        assertThatThrownBy(() -> attachment(display, mapEg, wp)).isInstanceOf(DataIntegrityViolationException.class);
        placement(display, mapEg, 0.4, 0.3);
        assertThatThrownBy(() -> placement(display, mapEg, 0.1, 0.1)).isInstanceOf(DataIntegrityViolationException.class);
        // waypoint of another map is rejected
        UUID other = waypoint(mapOg, 0.5, 0.5);
        assertThatThrownBy(() -> attachment(display, mapEg, other)).isInstanceOf(DataIntegrityViolationException.class);
        attachment(display, mapEg, wp);
        assertThatThrownBy(() -> attachment(display, mapEg, waypoint(mapEg, 0.6, 0.6)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cascadesTouchOnlyDisplayRows() throws Exception {
        UUID display = insertDisplay(floorEg, "A");
        token(display, "a".repeat(64), false);
        UUID wp = waypoint(mapEg, 0.5, 0.5);
        placement(display, mapEg, 0.4, 0.3);
        attachment(display, mapEg, wp);

        // waypoint deleted -> only the attachment goes
        db.update("delete from path_waypoint where id = ?", wp);
        assertThat(count("floor_display_path_attachment")).isZero();
        assertThat(count("floor_display_placement")).isEqualTo(1);

        // map deleted -> placement goes, display and token stay
        db.update("delete from floor_map where id = ?", mapEg);
        assertThat(count("floor_display_placement")).isZero();
        assertThat(count("floor_display")).isEqualTo(1);
        assertThat(count("floor_display_token")).isEqualTo(1);

        // display deleted -> token goes
        db.update("delete from floor_display where id = ?", display);
        assertThat(count("floor_display_token")).isZero();
    }

    // ---- helpers

    private UUID insertDisplay(UUID floor, String name) {
        UUID id = UUID.randomUUID();
        db.update("insert into floor_display(id,floor_id,name,created_at) values (?,?,?,now())", id, floor, name);
        return id;
    }

    private void token(UUID display, String hash, boolean revoked) {
        db.update("insert into floor_display_token(id,floor_display_id,token_hash,created_at,revoked_at) values (?,?,?,now(),"
                + (revoked ? "now()" : "null") + ")", UUID.randomUUID(), display, hash);
    }

    private void placement(UUID display, UUID map, double x, double y) {
        db.update("insert into floor_display_placement(floor_display_id,map_id,x,y) values (?,?,?,?)", display, map, x, y);
    }

    private void attachment(UUID display, UUID map, UUID waypoint) {
        db.update("insert into floor_display_path_attachment(floor_display_id,map_id,waypoint_id) values (?,?,?)",
                display, map, waypoint);
    }

    private long count(String table) {
        return db.queryForObject("select count(*) from " + table, Long.class);
    }

    private static Connection connect(String url) throws SQLException {
        return DriverManager.getConnection(url, POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static long count(Connection c, String table) throws SQLException {
        try (var rs = c.createStatement().executeQuery("select count(*) from " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static Map<String, String> fingerprint(Connection c) throws SQLException {
        Map<String, String> result = new LinkedHashMap<>();
        for (String table : TABLES) {
            try (var rs = c.createStatement().executeQuery("select count(*), coalesce(md5(string_agg(t::text, '|' order by t::text)), '') from "
                    + table + " t")) {
                rs.next();
                result.put(table, rs.getLong(1) + ":" + rs.getString(2));
            }
        }
        return result;
    }

    /** One building/floor with a map, rooms placed and attached, a connection with points, a network and a scale. */
    private static void seed(Connection c) throws SQLException {
        UUID building = UUID.randomUUID();
        UUID floor = UUID.randomUUID();
        UUID floor2 = UUID.randomUUID();
        UUID map = UUID.randomUUID();
        UUID map2 = UUID.randomUUID();
        UUID room = UUID.randomUUID();
        UUID room2 = UUID.randomUUID();
        UUID w1 = UUID.randomUUID();
        UUID w2 = UUID.randomUUID();
        UUID w3 = UUID.randomUUID();
        UUID w4 = UUID.randomUUID();
        UUID conn = UUID.randomUUID();
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        var s = c.createStatement();
        s.execute("insert into building(id,name) values ('" + building + "','Haus A')");
        s.execute("insert into floor(id,building_id,name) values ('" + floor + "','" + building + "','EG')");
        s.execute("insert into floor(id,building_id,name) values ('" + floor2 + "','" + building + "','1. OG')");
        s.execute("insert into room(id,name,floor_id) values ('" + room + "','A.101','" + floor + "')");
        s.execute("insert into room(id,name,floor_id) values ('" + room2 + "','A.102','" + floor + "')");
        for (UUID[] m : new UUID[][] {{map, floor}, {map2, floor2}}) {
            s.execute("insert into floor_map(id,floor_id,content_type,width_px,height_px) values ('" + m[0] + "','" + m[1]
                    + "','image/png',200,100)");
        }
        s.execute("insert into room_placement(room_id,map_id,x,y) values ('" + room + "','" + map + "',0.2,0.3)");
        s.execute("insert into room_placement(room_id,map_id,x,y) values ('" + room2 + "','" + map + "',0.8,0.3)");
        s.execute("insert into connection(id,name,type) values ('" + conn + "','Treppe 1','STAIRS')");
        s.execute("insert into connection_point(id,connection_id,map_id,x,y) values ('" + p1 + "','" + conn + "','" + map + "',0.5,0.5)");
        s.execute("insert into connection_point(id,connection_id,map_id,x,y) values ('" + p2 + "','" + conn + "','" + map2 + "',0.5,0.5)");
        for (UUID w : new UUID[] {w1, w2, w3}) {
            s.execute("insert into path_waypoint(id,map_id,x,y) values ('" + w + "','" + map + "',0.5,0.5)");
        }
        s.execute("insert into path_waypoint(id,map_id,x,y) values ('" + w4 + "','" + map2 + "',0.5,0.5)");
        UUID[] ordered = new UUID[] {w1, w2, w3};
        java.util.Arrays.sort(ordered, java.util.Comparator.comparing(UUID::toString));
        s.execute("insert into path_segment(id,map_id,a_id,b_id) values ('" + UUID.randomUUID() + "','" + map + "','" + ordered[0] + "','" + ordered[1] + "')");
        s.execute("insert into path_segment(id,map_id,a_id,b_id) values ('" + UUID.randomUUID() + "','" + map + "','" + ordered[1] + "','" + ordered[2] + "')");
        s.execute("insert into map_reference_segment(map_id,x1,y1,x2,y2,length_m) values ('" + map + "',0,0.5,1,0.5,20)");
        s.execute("insert into room_path_attachment(room_id,map_id,waypoint_id) values ('" + room + "','" + map + "','" + w1 + "')");
        s.execute("insert into connection_point_path_attachment(connection_point_id,map_id,waypoint_id) values ('" + p1 + "','" + map + "','" + w2 + "')");
    }
}
