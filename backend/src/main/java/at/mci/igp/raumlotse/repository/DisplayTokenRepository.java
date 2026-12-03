package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.DisplayToken;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisplayTokenRepository extends JpaRepository<DisplayToken, UUID> {

    Optional<DisplayToken> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    Optional<DisplayToken> findByRoomIdAndRevokedAtIsNull(UUID roomId);
}
