package br.com.fincontrol.creditcard;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

public interface CreditCardChargeRepository extends JpaRepository<CreditCardCharge, UUID> {
    List<CreditCardCharge> findAllByBilledOnBetweenOrderByChargedOnDesc(LocalDate start, LocalDate end);
    Optional<CreditCardCharge> findBySourceAndExternalId(String source, String externalId);
    List<CreditCardCharge> findByCreditCardIdAndSourceAndBilledOnGreaterThanEqual(UUID cardId, String source, LocalDate start);
    boolean existsByCreditCardId(UUID creditCardId);
}
