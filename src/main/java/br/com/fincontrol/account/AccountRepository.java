package br.com.fincontrol.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.util.Optional;
import java.time.Instant;
import org.springframework.data.jpa.repository.Query;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findBySourceAndExternalId(String source, String externalId);
    @Query("select max(a.syncedAt) from Account a")
    Instant lastSync();
}
