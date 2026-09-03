package br.com.fincontrol.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        UUID accountId,
        UUID categoryId,
        String description,
        BigDecimal amount,
        TransactionType type,
        LocalDate occurredOn,
        TransactionSource source,
        Instant createdAt
) {
    public static TransactionResponse from(FinancialTransaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getCategory() == null ? null : transaction.getCategory().getId(),
                transaction.getDescription(), transaction.getAmount(), transaction.getType(),
                transaction.getOccurredOn(), transaction.getSource(), transaction.getCreatedAt()
        );
    }
}
