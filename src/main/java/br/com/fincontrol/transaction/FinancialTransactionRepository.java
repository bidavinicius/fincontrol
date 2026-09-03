package br.com.fincontrol.transaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransaction, UUID> {
    List<FinancialTransaction> findAllByOccurredOnBetweenOrderByOccurredOnDesc(LocalDate start, LocalDate end);

    boolean existsByAccountId(UUID accountId);

    boolean existsByCategoryId(UUID categoryId);

    @Query(value = """
            SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE -amount END), 0)
            FROM transactions
            WHERE account_id = :accountId
            """, nativeQuery = true)
    BigDecimal calculateTransactionBalance(@Param("accountId") UUID accountId);
}
