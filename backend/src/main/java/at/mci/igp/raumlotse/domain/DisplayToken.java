package at.mci.igp.raumlotse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Read-only access secret of one room's door sign (feature 026). Only the SHA-256 hash of the secret is stored. */
@Entity
@Table(name = "display_token")
public class DisplayToken {

    @Id
    private UUID id;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    protected DisplayToken() {
    }

    public DisplayToken(UUID roomId, String tokenHash, Instant createdAt, UUID createdBy) {
        this.id = UUID.randomUUID();
        this.roomId = roomId;
        this.tokenHash = tokenHash;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
    }

    public UUID getId() { return id; }
    public UUID getRoomId() { return roomId; }
    public String getTokenHash() { return tokenHash; }
    public Instant getCreatedAt() { return createdAt; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getRevokedAt() { return revokedAt; }
    public Instant getLastUsedAt() { return lastUsedAt; }
    public boolean isActive() { return revokedAt == null; }
    public void revoke(Instant at) { this.revokedAt = at; }
    public void markUsed(Instant at) { this.lastUsedAt = at; }

    @Override
    public String toString() {
        return "DisplayToken[id=" + id + ", roomId=" + roomId + ", active=" + isActive() + "]";
    }
}
