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
 * Feature 028: V24 only adds a table. The first test migrates a separate database with seeded map data from V23 to V24
 * and compares every existing map table before and after; the rest checks the new constraints and cascades.
 */
class BuildingEntranceMigrationTest extends EntranceIntegrationSupport {

    @Test
    void migrationFromV23KeepsAllExistingMapDataUntouched() throws Exception {
        String dbName = "entrance_migration_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection admin = connect(POSTGRES.getJdbcUrl())) {
            admin.createStatement().execute("create database " + dbName);
        }
        String url = POSTGRES.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + dbName + "$1");
        Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").target("23").load().migrate();

        try (Connection c = connect(url)) {
            seed(c);
            Map<String, String> before = fingerprint(c);
            assertThat(before.get("path_waypoint")).startsWith("2:");

            Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                    .locations("classpath:db/migration").target("24").load().migrate();

            assertThat(fingerprint(c)).isEqualTo(before);
            assertThat(count(c, "building_entrance")).isZero();
        } finally {
            try (Connection admin = connect(POSTGRES.getJdbcUrl())) {
                admin.createStatement().execute("drop database " + dbName + " with (force)");
            }
        }
    }

    @Test
    void onlyOneEntrancePerBuilding() {
        insert(building, mapEg, 0.1, 0.5);
        assertThatThrownBy(() -> insert(building, mapEg, 0.2, 0.5)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void positionIsRequiredAndBoundedToFractions() {
        assertThatThrownBy(() -> insert(building, mapEg, 1.2, 0.5)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insert(building, mapEg, 0.5, -0.1)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("insert into building_entrance(id,building_id,map_id,x,y,created_at) "
                + "values (?,?,?,null,0.5,now())", UUID.randomUUID(), building, mapEg))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void waypointMustBelongToTheSameMap() throws Exception {
        UUID wpEg = waypoint(mapEg, 0.5, 0.5);
        UUID wpOg = waypoint(mapOg, 0.5, 0.5);
        UUID id = insert(building, mapEg, 0.1, 0.5);
        assertThatThrownBy(() -> db.update("update building_entrance set waypoint_id = ? where id = ?", wpOg, id))
                .isInstanceOf(DataIntegrityViolationException.class);
        db.update("update building_entrance set waypoint_id = ? where id = ?", wpEg, id);
    }

    @Test
    void cascadesTouchOnlyTheEntranceRow() throws Exception {
        UUID wp = waypoint(mapEg, 0.5, 0.5);
        UUID id = insert(building, mapEg, 0.1, 0.5);
        db.update("update building_entrance set waypoint_id = ? where id = ?", wp, id);

        // waypoint deleted -> the entrance stays, only the attachment is released
        db.update("delete from path_waypoint where id = ?", wp);
        assertThat(count("building_entrance")).isEqualTo(1);
        assertThat(db.queryForObject("select waypoint_id from building_entrance where id = ?", UUID.class, id)).isNull();

        // map deleted -> the entrance goes
        db.update("delete from floor_map where id = ?", mapEg);
        assertThat(count("building_entrance")).isZero();
    }

    // ---- helpers

    private UUID insert(UUID buildingId, UUID mapId, double x, double y) {
        UUID id = UUID.randomUUID();
        db.update("insert into building_entrance(id,building_id,map_id,x,y,created_at) values (?,?,?,?,?,now())", id,
                buildingId, mapId, x, y);
        return id;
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
        for (String table : List.of("building", "floor", "room", "floor_map", "room_placement", "path_waypoint",
                "path_segment", "room_path_attachment")) {
            try (var rs = c.createStatement().executeQuery(
                    "select count(*), coalesce(md5(string_agg(t::text, '|' order by t::text)), '') from " + table + " t")) {
                rs.next();
                result.put(table, rs.getLong(1) + ":" + rs.getString(2));
            }
        }
        return result;
    }

    private static void seed(Connection c) throws SQLException {
        UUID building = UUID.randomUUID();
        UUID floor = UUID.randomUUID();
        UUID map = UUID.randomUUID();
        UUID room = UUID.randomUUID();
        UUID w1 = UUID.randomUUID();
        UUID w2 = UUID.randomUUID();
        var s = c.createStatement();
        s.execute("insert into building(id,name) values ('" + building + "','Haus A')");
        s.execute("insert into floor(id,building_id,name) values ('" + floor + "','" + building + "','EG')");
        s.execute("insert into room(id,name,floor_id) values ('" + room + "','A.101','" + floor + "')");
        s.execute("insert into floor_map(id,floor_id,content_type,width_px,height_px) values ('" + map + "','" + floor
                + "','image/png',200,100)");
        s.execute("insert into room_placement(room_id,map_id,x,y) values ('" + room + "','" + map + "',0.2,0.3)");
        s.execute("insert into path_waypoint(id,map_id,x,y) values ('" + w1 + "','" + map + "',0.1,0.5)");
        s.execute("insert into path_waypoint(id,map_id,x,y) values ('" + w2 + "','" + map + "',0.5,0.5)");
        UUID[] o = new UUID[] {w1, w2};
        java.util.Arrays.sort(o, java.util.Comparator.comparing(UUID::toString));
        s.execute("insert into path_segment(id,map_id,a_id,b_id) values ('" + UUID.randomUUID() + "','" + map + "','"
                + o[0] + "','" + o[1] + "')");
        s.execute("insert into room_path_attachment(room_id,map_id,waypoint_id) values ('" + room + "','" + map + "','"
                + w1 + "')");
    }
}
