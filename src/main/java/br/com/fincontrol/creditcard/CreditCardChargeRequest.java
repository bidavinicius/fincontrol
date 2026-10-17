package br.com.fincontrol.creditcard;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A purchase the institution did not report. amount is the value of each installment; the installments are
 * placed on consecutive bills starting at firstBillMonth (yyyy-MM, the month in which the bill closes).
 */
public record CreditCardChargeRequest(@NotNull UUID creditCardId,
                                      @NotBlank @Size(max = 180) String description,
                                      @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
                                      @NotNull LocalDate purchaseDate,
                                      @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}") String firstBillMonth,
                                      @NotNull @Min(1) @Max(60) Integer installments) { }
