package br.com.fincontrol.transaction;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record TransactionRequest(
        @NotNull UUID accountId,
        UUID categoryId,
        @NotBlank @Size(max = 180) String description,
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 15, fraction = 2) BigDecimal amount,
        @NotNull TransactionType type,
        @NotNull LocalDate occurredOn,
        Boolean scheduled,
        TransactionRecurrence recurrence,
        LocalDate recurrenceEndOn,
        PaymentMethod paymentMethod,
        UUID creditCardId,
        UUID matchedScheduledTransactionId
) {
    public TransactionRequest(UUID accountId, UUID categoryId, String description, BigDecimal amount,
                              TransactionType type, LocalDate occurredOn) {
        this(accountId, categoryId, description, amount, type, occurredOn, false,
                TransactionRecurrence.NONE, null,
                type == TransactionType.EXPENSE ? PaymentMethod.DEBIT : PaymentMethod.NONE, null, null);
    }
}
