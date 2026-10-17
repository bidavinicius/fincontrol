package br.com.fincontrol.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String name,
        String institution,
        AccountType type,
        BigDecimal currentBalance,
        BigDecimal openingBalance,
        String currency,
        boolean active,
        Instant createdAt,
        String source,
        Instant syncedAt
    ) {
    public static AccountResponse from(Account account, BigDecimal calculatedBalance) {
        return new AccountResponse(
                account.getId(), account.getName(), account.getInstitution(), account.getType(),
                calculatedBalance, account.isImported() ? null : account.getCurrentBalance(), account.getCurrency(), account.isActive(), account.getCreatedAt(),
                account.getSource(), account.getSyncedAt()
        );
    }
}
