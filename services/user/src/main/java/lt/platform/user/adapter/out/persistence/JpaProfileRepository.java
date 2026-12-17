package lt.platform.user.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaProfileRepository extends JpaRepository<ProfileEntity, UUID> {}
