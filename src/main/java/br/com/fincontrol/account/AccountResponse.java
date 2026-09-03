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
        String currency,
        boolean active,
        Instant createdAt
    ) {
    public static AccountResponse from(Account account, BigDecimal calculatedBalance) {
        return new AccountResponse(
                account.getId(), account.getName(), account.getInstitution(), account.getType(),
                calculatedBalance, account.getCurrency(), account.isActive(), account.getCreatedAt()
        );
    }
}
