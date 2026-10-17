package br.com.fincontrol.planning;

import br.com.fincontrol.transaction.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PlannedEntryRequest(
        @NotBlank @Size(max = 180) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 15, fraction = 2) BigDecimal amount,
        @NotNull TransactionType type,
        @NotNull LocalDate scheduledOn,
        UUID creditCardId,
        boolean deductFromCardBill
) { }
