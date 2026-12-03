package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.FloorDisplay;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FloorDisplayRepository extends JpaRepository<FloorDisplay, UUID> {

    List<FloorDisplay> findByFloorId(UUID floorId);

    boolean existsByFloorIdAndNameIgnoreCase(UUID floorId, String name);

    boolean existsByFloorIdAndNameIgnoreCaseAndIdNot(UUID floorId, String name, UUID id);
}
