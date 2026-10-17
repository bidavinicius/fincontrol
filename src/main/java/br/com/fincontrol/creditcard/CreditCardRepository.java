package br.com.fincontrol.creditcard;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;
import java.util.List;
import java.time.Instant;
import org.springframework.data.jpa.repository.Query;

public interface CreditCardRepository extends JpaRepository<CreditCard, UUID> {
    Optional<CreditCard> findBySourceAndExternalId(String source, String externalId);
    List<CreditCard> findAllBySource(String source);
    @Query("select max(c.syncedAt) from CreditCard c")
    Instant lastSync();
}
