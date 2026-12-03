package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.DisplayDevice;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisplayDeviceRepository extends JpaRepository<DisplayDevice, UUID> {

    Optional<DisplayDevice> findByDeviceId(String deviceId);

    Optional<DisplayDevice> findByFriendlyId(String friendlyId);

    boolean existsByFriendlyId(String friendlyId);

    List<DisplayDevice> findAllByOrderByCreatedAtAsc();
}
