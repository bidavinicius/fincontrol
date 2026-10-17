package br.com.fincontrol.investment;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record InvestmentRequest(
        @NotBlank @Size(max = 180) String name,
        @Size(max = 80) String code,
        @NotBlank @Size(max = 100) String institution,
        @NotNull InvestmentType type,
        @DecimalMin("0") @Digits(integer = 15, fraction = 8) BigDecimal quantity,
        @DecimalMin("0") @Digits(integer = 15, fraction = 2) BigDecimal investedAmount,
        @NotNull @DecimalMin("0") @Digits(integer = 15, fraction = 2) BigDecimal currentValue,
        @NotNull LocalDate referenceDate
) {
}
