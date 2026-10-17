package br.com.fincontrol.planning;

import br.com.fincontrol.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PlannedEntryResponse(UUID id, String description, BigDecimal amount, TransactionType type,
                                   LocalDate scheduledOn, UUID creditCardId, boolean deductFromCardBill) {
    public static PlannedEntryResponse from(PlannedEntry entry) {
        return new PlannedEntryResponse(entry.getId(), entry.getDescription(), entry.getAmount(), entry.getType(),
                entry.getScheduledOn(), entry.getCreditCard() == null ? null : entry.getCreditCard().getId(),
                entry.isDeductFromCardBill());
    }
}
