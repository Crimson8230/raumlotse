package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Feature 027: administration of floor displays and their tokens (US6). */
class FloorDisplayAdminIntegrationTest extends FloorDisplayIntegrationSupport {

    private static final java.util.concurrent.atomic.AtomicInteger NEXT_CLIENT = new java.util.concurrent.atomic.AtomicInteger(1);

    private String json(String name) {
        return "{\"name\":\"" + name + "\"}";
    }

    @Test
    void adminCreatesListsRenamesAndDeletesDisplays() throws Exception {
        mvc.perform(post("/api/admin/floors/" + floorEg + "/displays").contentType(MediaType.APPLICATION_JSON)
                        .content(json("Aufzugsflur")).with(actor(admin)).with(csrf()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Aufzugsflur"))
                .andExpect(jsonPath("$.floorId").value(floorEg.toString()))
                .andExpect(jsonPath("$.buildingName").value("Haus A")).andExpect(jsonPath("$.floorName").value("EG"))
                .andExpect(jsonPath("$.pathStatus").value("NOT_PLACED"))
                .andExpect(jsonPath("$.token.active").value(false));
        UUID id = display(floorEg, "Haupteingang");

        mvc.perform(get("/api/admin/floors/" + floorEg + "/displays").with(actor(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        mvc.perform(put("/api/admin/floor-displays/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(json("Foyer")).with(actor(admin)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Foyer"));

        var before = snapshotMapTables();
        mvc.perform(delete("/api/admin/floor-displays/" + id).with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(snapshotMapTables()).isEqualTo(before);
        mvc.perform(delete("/api/admin/floor-displays/" + id).with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void nameRulesAreEnforced() throws Exception {
        display(floorEg, "Aufzugsflur");
        for (String bad : new String[] {"", "   ", "x".repeat(81)}) {
            mvc.perform(post("/api/admin/floors/" + floorEg + "/displays").contentType(MediaType.APPLICATION_JSON)
                            .content(json(bad)).with(actor(admin)).with(csrf()))
                    .andExpect(status().isUnprocessableContent());
        }
        mvc.perform(post("/api/admin/floors/" + floorEg + "/displays").contentType(MediaType.APPLICATION_JSON)
                        .content(json("aufzugsflur")).with(actor(admin)).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/admin/floors/" + UUID.randomUUID() + "/displays").contentType(MediaType.APPLICATION_JSON)
                        .content(json("A")).with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
        UUID second = display(floorEg, "Zweites");
        mvc.perform(put("/api/admin/floor-displays/" + second).contentType(MediaType.APPLICATION_JSON)
                        .content(json("AUFZUGSFLUR")).with(actor(admin)).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/floor-displays/" + UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content(json("A")).with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void tokenSecretIsShownOnlyOnCreationAndRotationReplacesIt() throws Exception {
        UUID id = display(floorEg, "A");
        mvc.perform(get("/api/admin/floor-displays/" + id + "/token").with(actor(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.secret").doesNotExist());

        String first = token(id);
        assertThat(first).hasSize(43);
        mvc.perform(get("/api/admin/floor-displays/" + id + "/token").with(actor(admin)))
                .andExpect(jsonPath("$.active").value(true)).andExpect(jsonPath("$.secret").doesNotExist())
                .andExpect(jsonPath("$.createdAt").exists());
        mvc.perform(get("/api/admin/floors/" + floorEg + "/displays").with(actor(admin)))
                .andExpect(jsonPath("$[0].token.active").value(true)).andExpect(jsonPath("$[0].token.secret").doesNotExist());

        feed(first).andExpect(status().isOk());
        String second = token(id);
        assertThat(second).isNotEqualTo(first);
        feed(first).andExpect(status().isUnauthorized());
        feed(second).andExpect(status().isOk());

        mvc.perform(delete("/api/admin/floor-displays/" + id + "/token").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        feed(second).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/floor-displays/" + id + "/token").with(actor(admin)))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void onlyAdministratorsMayAdministerDisplays() throws Exception {
        UUID id = display(floorEg, "A");
        mvc.perform(get("/api/admin/floors/" + floorEg + "/displays").with(actor(user))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/floors/" + floorEg + "/displays").contentType(MediaType.APPLICATION_JSON)
                .content(json("B")).with(actor(user)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/floor-displays/" + id + "/token").with(actor(user)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/floor-displays/" + id).with(actor(user)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownDisplayTokenEndpointsAre404() throws Exception {
        UUID unknown = UUID.randomUUID();
        mvc.perform(get("/api/admin/floor-displays/" + unknown + "/token").with(actor(admin))).andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/floor-displays/" + unknown + "/token").with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/admin/floor-displays/" + unknown + "/token").with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions feed(String secret) throws Exception {
        return mvc.perform(get("/api/floor-display").header("Authorization", "Bearer " + secret).with(r -> {
            r.setRemoteAddr("10.60.0." + NEXT_CLIENT.getAndIncrement());
            return r;
        }));
    }
}
