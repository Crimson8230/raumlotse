package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.FloorDisplayToken;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FloorDisplayTokenRepository extends JpaRepository<FloorDisplayToken, UUID> {

    Optional<FloorDisplayToken> findByFloorDisplayIdAndRevokedAtIsNull(UUID floorDisplayId);

    Optional<FloorDisplayToken> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    List<FloorDisplayToken> findByFloorDisplayIdInAndRevokedAtIsNull(List<UUID> floorDisplayIds);
}
