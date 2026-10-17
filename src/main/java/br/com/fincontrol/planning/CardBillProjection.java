package br.com.fincontrol.planning;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A card bill counted as an expense in the month it closes. awaitingPayment is false only for a closed bill
 * whose due date has passed: its payment is already reflected in the checking balance.
 */
public record CardBillProjection(UUID creditCardId, String creditCardName, String institution, BigDecimal amount,
                                 String status, LocalDate closingDate, boolean closingEstimated,
                                 LocalDate dueDate, int chargeCount,
                                 boolean awaitingPayment) { }
