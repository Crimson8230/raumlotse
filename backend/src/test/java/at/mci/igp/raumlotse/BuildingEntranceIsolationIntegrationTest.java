package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Feature 028 (quickstart step 6): entrance operations and deleting the things it points to change only its own row. */
class BuildingEntranceIsolationIntegrationTest extends EntranceIntegrationSupport {

    @Test
    void everyEntranceOperationLeavesTheExistingMapDataUntouched() throws Exception {
        UUID a = waypoint(mapEg, 0.1, 0.5);
        UUID b = waypoint(mapEg, 0.5, 0.5);
        segment(mapEg, a, b);
        roomAt(mapEg, roomEg, b, 0.5, 0.5);
        Map<String, String> before = snapshotMapTables();

        setEntrance(mapEg, 0.1, 0.5);
        attachEntrance(mapEg, a);
        setEntrance(mapEg, 0.2, 0.4);
        mvc.perform(delete("/api/maps/" + mapEg + "/entrance/path-attachment").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        attachEntrance(mapEg, b);
        mvc.perform(delete("/api/maps/" + mapEg + "/entrance").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(snapshotMapTables()).isEqualTo(before);
    }

    @Test
    void deletingTheWaypointOnlyReleasesTheAttachmentAndDeletingTheMapRemovesTheEntrance() throws Exception {
        UUID a = waypoint(mapEg, 0.1, 0.5);
        entranceAt(mapEg, a, 0.1, 0.5);

        mvc.perform(delete("/api/maps/" + mapEg + "/waypoints/" + a).with(actor(admin)).with(csrf()))
                .andExpect(status().is2xxSuccessful());
        assertThat(db.queryForObject("select count(*) from building_entrance", Long.class)).isEqualTo(1);
        assertThat(db.queryForObject("select waypoint_id from building_entrance", UUID.class)).isNull();

        db.update("delete from floor_map where id = ?", mapEg);
        assertThat(db.queryForObject("select count(*) from building_entrance", Long.class)).isZero();
    }
}
