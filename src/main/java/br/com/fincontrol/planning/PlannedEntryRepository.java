package br.com.fincontrol.planning;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PlannedEntryRepository extends JpaRepository<PlannedEntry, UUID> {
    List<PlannedEntry> findAllByScheduledOnBetweenOrderByScheduledOnAsc(LocalDate start, LocalDate end);
    boolean existsByCreditCardId(UUID creditCardId);
}
