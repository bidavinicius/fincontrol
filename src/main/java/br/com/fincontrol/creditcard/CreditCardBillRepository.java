package br.com.fincontrol.creditcard;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreditCardBillRepository extends JpaRepository<CreditCardBill, UUID> {
    Optional<CreditCardBill> findByExternalId(String externalId);
    List<CreditCardBill> findAllByClosingDateBetween(LocalDate start, LocalDate end);
    List<CreditCardBill> findByCreditCardId(UUID creditCardId);
}
