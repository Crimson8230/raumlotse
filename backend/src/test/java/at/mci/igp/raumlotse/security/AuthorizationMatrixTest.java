package at.mci.igp.raumlotse.security;

import static org.assertj.core.api.Assertions.assertThat;

import at.mci.igp.raumlotse.domain.PermissionCode;
import at.mci.igp.raumlotse.service.RoleAccessFilter;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Every mapped protected action must have a server-side authorization rule. */
class AuthorizationMatrixTest {
    @Test void everyMappedEndpointIsClassified() throws Exception {
        var missing = new ArrayList<String>();
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        for (var definition : scanner.findCandidateComponents("at.mci.igp.raumlotse.controller")) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            String prefix = path(AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class));
            for (Method method : type.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) continue;
                String route = (prefix + path(mapping)).replaceAll("\\{[^}]+}", "example-id");
                for (var verb : mapping.method()) {
                    String key = verb.name() + " " + route;
                    if (List.of("GET /api/health", "GET /api/auth/csrf", "POST /api/auth/login").contains(key)
                            || PUBLIC_DISPLAY_ENDPOINTS.contains(key))
                        continue;
                    if (RoleAccessFilter.classify(verb.name(), route) == null) missing.add(key);
                }
            }
        }
        assertThat(missing).isEmpty();
    }

    /**
     * Feature 026: endpoints without session and role. Each one authenticates by its own header token inside its
     * controller (display token, device access token, or an unguessable image name; the short link only redirects).
     * Adding an entry here is a security decision.
     */
    private static final List<String> PUBLIC_DISPLAY_ENDPOINTS = List.of("GET /api/setup", "GET /api/display",
            "GET /api/display/image/example-id", "POST /api/log", "GET /api/door-sign", "GET /api/c/example-id",
            "GET /api/floor-display");

    @Test void publicDisplayEndpointsHaveNoRoleRuleSoTheyCannotBeMistakenForUserActions() {
        for (String endpoint : PUBLIC_DISPLAY_ENDPOINTS) {
            String[] parts = endpoint.split(" ");
            assertThat(RoleAccessFilter.classify(parts[0], parts[1])).as(endpoint).isNull();
        }
    }

    @Test void displayAdministrationIsAdminOnly() {
        var admin = new RoleAccessFilter.Rule(null, true);
        assertThat(RoleAccessFilter.classify("GET", "/api/admin/display-devices")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("PUT", "/api/admin/display-devices/example-id/room")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/admin/display-devices/example-id/room")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("PUT", "/api/admin/rooms/example-id/display-token")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/admin/rooms/example-id/display-token")).isEqualTo(admin);
    }

    /** Feature 027: floor displays are administered by admins; placement is map maintenance; reading needs READ. */
    @Test void floorDisplayAdministrationAndPlacementAreProtected() {
        var admin = new RoleAccessFilter.Rule(null, true);
        assertThat(RoleAccessFilter.classify("GET", "/api/admin/floors/example-id/displays")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("POST", "/api/admin/floors/example-id/displays")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("PUT", "/api/admin/floor-displays/example-id")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/admin/floor-displays/example-id")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("GET", "/api/admin/floor-displays/example-id/token")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("PUT", "/api/admin/floor-displays/example-id/token")).isEqualTo(admin);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/admin/floor-displays/example-id/token")).isEqualTo(admin);
        var manage = new RoleAccessFilter.Rule(PermissionCode.MAP_MANAGE, false);
        assertThat(RoleAccessFilter.classify("PUT", "/api/maps/example-id/floor-displays/example-id/placement")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/maps/example-id/floor-displays/example-id/placement")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("PUT", "/api/maps/example-id/floor-displays/example-id/path-attachment")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/maps/example-id/floor-displays/example-id/path-attachment")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("GET", "/api/maps/example-id/floor-displays"))
                .isEqualTo(new RoleAccessFilter.Rule(PermissionCode.READ, false));
        assertThat(RoleAccessFilter.classify("POST", "/api/maps/example-id/floor-displays")).isNull();
    }

    /** Feature 028: the entrance is map maintenance (MAP_MANAGE); reading it and the directions needs READ. */
    @Test void entranceAndDirectionsAreProtected() {
        var read = new RoleAccessFilter.Rule(PermissionCode.READ, false);
        var manage = new RoleAccessFilter.Rule(PermissionCode.MAP_MANAGE, false);
        assertThat(RoleAccessFilter.classify("GET", "/api/rooms/example-id/directions")).isEqualTo(read);
        assertThat(RoleAccessFilter.classify("GET", "/api/maps/example-id/entrance")).isEqualTo(read);
        assertThat(RoleAccessFilter.classify("PUT", "/api/maps/example-id/entrance")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/maps/example-id/entrance")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("PUT", "/api/maps/example-id/entrance/path-attachment")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/maps/example-id/entrance/path-attachment")).isEqualTo(manage);
        assertThat(RoleAccessFilter.classify("POST", "/api/maps/example-id/entrance")).isNull();
        assertThat(RoleAccessFilter.classify("POST", "/api/rooms/example-id/directions")).isNull();
    }

    @Test void favoriteRoomsOfTheCurrentUserNeedReadPermission() {
        var read = new RoleAccessFilter.Rule(PermissionCode.READ, false);
        assertThat(RoleAccessFilter.classify("GET", "/api/me/favorite-rooms")).isEqualTo(read);
        assertThat(RoleAccessFilter.classify("PUT", "/api/me/favorite-rooms/example-id")).isEqualTo(read);
        assertThat(RoleAccessFilter.classify("DELETE", "/api/me/favorite-rooms/example-id")).isEqualTo(read);
        assertThat(RoleAccessFilter.classify("POST", "/api/me/favorite-rooms/example-id")).isNull();
    }

    @Test void unknownAndAlternateMethodsNeverGrantAnAction() {
        assertThat(RoleAccessFilter.classify("POST", "/api/new-action")).isNull();
        assertThat(RoleAccessFilter.classify("HEAD", "/api/buildings")).isEqualTo(
                RoleAccessFilter.classify("GET", "/api/buildings"));
        assertThat(RoleAccessFilter.classify("OPTIONS", "/api/buildings")).isEqualTo(
                RoleAccessFilter.classify("GET", "/api/buildings"));
    }

    private static String path(RequestMapping mapping) {
        return mapping == null || mapping.path().length == 0 ? "" : mapping.path()[0];
    }
}
