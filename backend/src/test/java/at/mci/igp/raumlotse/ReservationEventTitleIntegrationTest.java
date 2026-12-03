package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Feature 022: public event title, end to end through the real filter chain (contracts/reservations-api-delta.yaml). */
class ReservationEventTitleIntegrationTest extends MapIntegrationSupport {

    UUID owner;
    UUID stranger;
    UUID arrangement;

    @BeforeEach
    void people() {
        owner = account("owner@example.test", "STUDENT");
        stranger = account("stranger@example.test", "STUDENT");
        arrangement = UUID.randomUUID();
        db.update("insert into seating_arrangement(id,room_id,name,max_capacity) values (?,?,?,?)",
                arrangement, roomEg, "Theater", 30);
    }

    private static String json(String titleField, Instant start) {
        return """
                {"startTime":"%s","endTime":"%s","seatingArrangementId":"%%s",
                 "expectedAttendees":5,"reservedFor":"Gast","note":"private note"%s}
                """.formatted(start, start.plus(1, ChronoUnit.HOURS), titleField);
    }

    private org.springframework.test.web.servlet.ResultActions createAs(UUID as, String titleField, Instant start)
            throws Exception {
        return mvc.perform(post("/api/rooms/" + roomEg + "/reservations").with(actor(as)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(titleField, start).formatted(arrangement)));
    }

    private UUID book(UUID as, String title, Instant start) throws Exception {
        String body = createAs(as, ",\"eventTitle\":\"" + title + "\"", start).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private Instant future() {
        return Instant.now().plus(2, ChronoUnit.DAYS);
    }

    // ---- US1 -----------------------------------------------------------------------------------------------

    @Test
    void createStoresTrimmedTitleAndOwnerSeesIt() throws Exception {
        String body = createAs(owner, ",\"eventTitle\":\"  Statistik I, Übung  \"", future())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.eventTitle").value("Statistik I, Übung"))
                .andReturn().getResponse().getContentAsString();
        UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
        mvc.perform(get("/api/reservations/" + id).with(actor(owner)))
                .andExpect(jsonPath("$.eventTitle").value("Statistik I, Übung"));
        mvc.perform(get("/api/reservations/my-upcoming").with(actor(owner)))
                .andExpect(jsonPath("$[0].eventTitle").value("Statistik I, Übung"));
    }

    @Test
    void createWithoutBlankTooLongOrMultilineTitleIsRefusedAtTheField() throws Exception {
        for (String field : new String[] {"", ",\"eventTitle\":\"\"", ",\"eventTitle\":\"   \"",
                ",\"eventTitle\":\"" + "a".repeat(101) + "\"", ",\"eventTitle\":\"Zeile 1\\nZeile 2\""}) {
            createAs(owner, field, future()).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[?(@.field=='eventTitle')]").exists());
        }
        assertThat(db.queryForObject("select count(*) from reservation", Integer.class)).isZero();
    }

    @Test
    void editRulesFollowTheDataModel() throws Exception {
        UUID id = book(owner, "Alt", future());
        String path = "/api/reservations/" + id;

        mvc.perform(patch(path).with(actor(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedAttendees\":7}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.eventTitle").value("Alt"));
        mvc.perform(patch(path).with(actor(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventTitle\":\"Neu\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.eventTitle").value("Neu"));
        mvc.perform(patch(path).with(actor(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventTitle\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='eventTitle')]").exists());
        assertThat(db.queryForObject("select event_title from reservation where id=?", String.class, id))
                .isEqualTo("Neu");
    }

    @Test
    void moderatorReplacesButCannotClearAnotherUsersTitleAndStrangerGetsNotFound() throws Exception {
        UUID id = book(owner, "Max Mustermann Sprechstunde", future());
        String path = "/api/reservations/" + id;

        mvc.perform(patch(path).with(actor(stranger)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventTitle\":\"gekapert\"}")).andExpect(status().isNotFound());
        mvc.perform(patch(path).with(actor(admin)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventTitle\":\"Sprechstunde\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.eventTitle").value("Sprechstunde"));
        mvc.perform(patch(path).with(actor(admin)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventTitle\":\"\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/rooms/" + roomEg + "/reservations").with(actor(stranger)))
                .andExpect(jsonPath("$[0].eventTitle").value("Sprechstunde"));
    }

    // ---- US2: privacy matrix -------------------------------------------------------------------------------

    @Test
    void otherUsersSeeTimeWindowStatusAndTitleButNothingPersonal() throws Exception {
        book(owner, "Statistik I, Übung", future());

        mvc.perform(get("/api/rooms/" + roomEg + "/reservations").with(actor(stranger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventTitle").value("Statistik I, Übung"))
                .andExpect(jsonPath("$[0].startTime").exists())
                .andExpect(jsonPath("$[0].status").value("RESERVED"))
                .andExpect(jsonPath("$[0].ownedByMe").value(false))
                .andExpect(jsonPath("$[0].reservedFor").doesNotExist())
                .andExpect(jsonPath("$[0].createdBy").doesNotExist())
                .andExpect(jsonPath("$[0].note").doesNotExist())
                .andExpect(jsonPath("$[0].expectedAttendees").doesNotExist())
                .andExpect(jsonPath("$[0].seatingArrangement").doesNotExist());
    }

    @Test
    void cancelledAndExpiredReservationsOfOthersCarryNoTitle() throws Exception {
        UUID cancelled = book(owner, "Abgesagt", future());
        UUID expired = book(owner, "Verfallen", future().plus(1, ChronoUnit.DAYS));
        db.update("update reservation set status='CANCELLED' where id=?", cancelled);
        db.update("update reservation set status='EXPIRED' where id=?", expired);

        String others = mvc.perform(get("/api/rooms/" + roomEg + "/reservations").with(actor(stranger)))
                .andReturn().getResponse().getContentAsString();
        assertThat(others).doesNotContain("Abgesagt").doesNotContain("Verfallen");
        // The owner's own history still shows them (FR-010).
        mvc.perform(get("/api/reservations/" + cancelled).with(actor(owner)))
                .andExpect(jsonPath("$.eventTitle").value("Abgesagt"));
    }

    @Test
    void managersSeeTitleTogetherWithAllDetails() throws Exception {
        UUID id = book(owner, "Statistik I, Übung", future());
        mvc.perform(get("/api/reservations/" + id).with(actor(admin)))
                .andExpect(jsonPath("$.eventTitle").value("Statistik I, Übung"))
                .andExpect(jsonPath("$.reservedFor").value("Gast"))
                .andExpect(jsonPath("$.note").value("private note"));
    }

    // ---- US4: old reservations -----------------------------------------------------------------------------

    @Test
    void oldReservationWithoutTitleShowsNoTitleAndNeedsOneForEditsOnly() throws Exception {
        UUID id = book(owner, "Wird entfernt", future());
        db.update("update reservation set event_title = null where id=?", id);
        String path = "/api/reservations/" + id;

        mvc.perform(get(path).with(actor(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.eventTitle").doesNotExist());
        mvc.perform(get("/api/rooms/" + roomEg + "/reservations").with(actor(stranger)))
                .andExpect(jsonPath("$[0].eventTitle").doesNotExist());
        mvc.perform(patch(path).with(actor(owner)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"expectedAttendees\":7}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Veranstaltung")));
        mvc.perform(post(path + "/cancel").with(actor(owner)).with(csrf())).andExpect(status().isOk());
    }
}
