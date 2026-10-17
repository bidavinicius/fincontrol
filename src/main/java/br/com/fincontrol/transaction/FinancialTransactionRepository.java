package br.com.fincontrol.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.Optional;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, UUID> {
    List<FinancialTransaction> findAllByOccurredOnBetweenOrderByOccurredOnDesc(LocalDate start, LocalDate end);
    List<FinancialTransaction> findAllByScheduledTrueAndOccurredOnLessThanEqualOrderByOccurredOnDesc(LocalDate end);

    boolean existsByAccountId(UUID accountId);

    boolean existsByCategoryId(UUID categoryId);
    boolean existsByCreditCardId(UUID creditCardId);
    List<FinancialTransaction> findByCategoryIsNull();

    Optional<FinancialTransaction> findBySourceAndExternalId(TransactionSource source, String externalId);
    Optional<FinancialTransaction> findFirstByScheduledTrueAndTypeAndAutoMatchDescriptionAndAutoMatchAmount(
            TransactionType type, String autoMatchDescription, BigDecimal autoMatchAmount);
    List<FinancialTransaction> findByAccountIdAndSourceAndOccurredOnGreaterThanEqual(
            UUID accountId, TransactionSource source, LocalDate start);

    @Query(value = """
            SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0)
            FROM transactions
            WHERE account_id = :accountId
              AND scheduled = FALSE
              AND occurred_on <= CURRENT_DATE
              AND (type = 'INCOME' OR payment_method = 'DEBIT')
            """, nativeQuery = true)
    BigDecimal calculateTransactionBalance(@Param("accountId") UUID accountId);
}
