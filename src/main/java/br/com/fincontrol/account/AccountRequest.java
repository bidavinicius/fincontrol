package br.com.fincontrol.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;

public record AccountRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 100) String institution,
        @NotNull AccountType type,
        @NotNull @Digits(integer = 15, fraction = 2) BigDecimal currentBalance
) {
}
