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
        LocalDate chargedOn,
        boolean scheduled,
        TransactionRecurrence recurrence,
        LocalDate recurrenceEndOn,
        PaymentMethod paymentMethod,
        UUID creditCardId,
        String creditCardName,
        LocalDate seriesStartedOn,
        TransactionSource source,
        Instant createdAt,
        boolean recurrenceOccurrence,
        UUID matchedScheduledTransactionId,
        String matchedScheduledDescription
) {
    public static TransactionResponse from(FinancialTransaction transaction) {
        return from(transaction, transaction.getOccurredOn(), false);
    }

    public static TransactionResponse from(FinancialTransaction transaction, LocalDate occurrenceDate,
                                           boolean recurrenceOccurrence) {
        return from(transaction, occurrenceDate, transaction.getChargedOn(), recurrenceOccurrence);
    }

    public static TransactionResponse from(FinancialTransaction transaction, LocalDate occurrenceDate,
                                           LocalDate chargedOn, boolean recurrenceOccurrence) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getAccount().getId(),
                transaction.getCategory() == null ? null : transaction.getCategory().getId(),
                transaction.getDescription(), transaction.getAmount(), transaction.getType(),
                occurrenceDate, chargedOn, transaction.isScheduled(), transaction.getRecurrence(), transaction.getRecurrenceEndOn(),
                transaction.getPaymentMethod(),
                transaction.getCreditCard() == null ? null : transaction.getCreditCard().getId(),
                transaction.getCreditCard() == null ? null : transaction.getCreditCard().getName(),
                transaction.getChargedOn() == null ? transaction.getOccurredOn() : transaction.getChargedOn(),
                transaction.getSource(), transaction.getCreatedAt(), recurrenceOccurrence,
                transaction.getMatchedScheduledTransaction() == null ? null : transaction.getMatchedScheduledTransaction().getId(),
                transaction.getMatchedScheduledTransaction() == null ? null : transaction.getMatchedScheduledTransaction().getDescription()
        );
    }
}
