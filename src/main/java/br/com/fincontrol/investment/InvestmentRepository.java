package br.com.fincontrol.investment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface InvestmentRepository extends JpaRepository<Investment, UUID> {
    Optional<Investment> findBySourceAndExternalId(String source, String externalId);
    List<Investment> findBySourceAndItemId(String source, String itemId);
    @Query("select max(i.syncedAt) from Investment i")
    Instant lastSync();
}
