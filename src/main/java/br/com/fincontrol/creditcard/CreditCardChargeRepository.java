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
    List<CreditCardCharge> findAllBySeriesId(UUID seriesId);
    List<CreditCardCharge> findByCreditCardIdAndSource(UUID cardId, String source);

    /** Date of the newest purchase actually listed by the institution (inferred installments excluded). */
    @org.springframework.data.jpa.repository.Query(
            "select max(c.chargedOn) from CreditCardCharge c where c.creditCard.id = :cardId and c.projected = false and c.source = 'PLUGGY' and c.amount > 0 and c.chargedOn <= :today")
    LocalDate latestListedPurchase(@org.springframework.data.repository.query.Param("cardId") UUID cardId,
                                   @org.springframework.data.repository.query.Param("today") LocalDate today);
}
