package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

/** Display token status of a room (feature 026). {@code token} is set only in the response that created it. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DisplayTokenResponse(boolean active, Instant createdAt, Instant lastUsedAt, String token) {

    public static DisplayTokenResponse inactive() {
        return new DisplayTokenResponse(false, null, null, null);
    }
}
