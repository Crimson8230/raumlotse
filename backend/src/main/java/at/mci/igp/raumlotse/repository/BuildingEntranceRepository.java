package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.BuildingEntrance;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BuildingEntranceRepository extends JpaRepository<BuildingEntrance, UUID> {

    Optional<BuildingEntrance> findByBuildingId(UUID buildingId);

    Optional<BuildingEntrance> findByMapId(UUID mapId);
}
