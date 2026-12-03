package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/** Token status of a floor display (feature 027). {@code secret} is set only in the response that created it. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FloorDisplayTokenResponse(boolean active, Instant createdAt, Instant lastUsedAt, String secret) {

    public static FloorDisplayTokenResponse inactive() {
        return new FloorDisplayTokenResponse(false, null, null, null);
    }
}
