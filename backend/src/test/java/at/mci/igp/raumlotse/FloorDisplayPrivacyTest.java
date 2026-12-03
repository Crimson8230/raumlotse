package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;

import at.mci.igp.raumlotse.dto.FloorDisplayFeedResponse;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Feature 027: the public feed has an explicit field allowlist, so no personal data can slip in unnoticed. */
class FloorDisplayPrivacyTest {

    private static List<String> fields(Class<?> type) {
        return Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
    }

    @Test
    void feedFieldsAreExactlyTheAllowlist() {
        assertThat(fields(FloorDisplayFeedResponse.class))
                .containsExactlyInAnyOrder("buildingName", "floorName", "generatedAt", "display", "rooms");
        assertThat(fields(FloorDisplayFeedResponse.DisplayInfo.class)).containsExactlyInAnyOrder("name", "pathStatus");
        assertThat(fields(FloorDisplayFeedResponse.RoomEntry.class)).containsExactlyInAnyOrder(
                "roomId", "name", "status", "current", "next", "route", "routeReason");
        assertThat(fields(FloorDisplayFeedResponse.EventSlot.class)).containsExactlyInAnyOrder("title", "start", "end");
        assertThat(fields(FloorDisplayFeedResponse.Route.class)).containsExactlyInAnyOrder("direction", "meters", "seconds");
    }
}
