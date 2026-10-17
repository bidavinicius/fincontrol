package br.com.fincontrol.creditcard;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A synchronized card and its bill for the selected month (the month in which the bill closes).
 * billStatus: CLOSED (bill returned by the institution), OPEN (bill returned but closing in the future)
 * or PENDING (no bill yet; total of pending purchases projected to that closing).
 * billAmountEstimated is true when the amount is the sum of the purchases (including projected installments)
 * instead of a total reported by the institution.
 * sourceUpdatedAt is when Meu Pluggy last refreshed the institution data and latestPurchaseOn the newest purchase
 * it listed: anything bought after that is not in the data yet.
 */
public record CreditCardResponse(UUID id, String name, String institution, BigDecimal creditLimit,
                                 BigDecimal availableLimit, Instant syncedAt,
                                 BigDecimal billAmount, boolean billAmountEstimated, String billStatus, LocalDate billClosingDate,
                                 boolean billClosingEstimated, LocalDate billDueDate,
                                 int chargeCount, List<CreditCardChargeResponse> charges,
                                 Instant sourceUpdatedAt, LocalDate latestPurchaseOn) { }
