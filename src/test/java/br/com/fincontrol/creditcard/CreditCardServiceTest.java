package br.com.fincontrol.creditcard;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CreditCardServiceTest {
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private final YearMonth month = YearMonth.of(2026, 9);
    private final CreditCardRepository cards = mock(CreditCardRepository.class);
    private final CreditCardChargeRepository charges = mock(CreditCardChargeRepository.class);
    private final CreditCardBillRepository bills = mock(CreditCardBillRepository.class);
    private final CreditCard card = importedCard();

    private CreditCardService service(LocalDate today) {
        return new CreditCardService(cards, charges, bills,
                Clock.fixed(today.atStartOfDay(ZONE).toInstant(), ZONE));
    }

    private static CreditCard importedCard() {
        CreditCard card = new CreditCard();
        card.updateImported("Mastercard", "Banco", new BigDecimal("5000.00"),
                new BigDecimal("420.50"), new BigDecimal("4579.50"), "external", "item");
        return card;
    }

    @Test void shouldUseTheBillThatClosesInTheMonthWithValuesFromTheInstitution() {
        CreditCardBill bill = new CreditCardBill(card, "bill");
        bill.update(card, LocalDate.of(2026, 10, 10), LocalDate.of(2026, 9, 30), false, new BigDecimal("315.25"));
        CreditCardCharge purchase = CreditCardCharge.imported(card, "charge", "Mercado", new BigDecimal("315.25"),
                LocalDate.of(2026, 9, 12), LocalDate.of(2026, 9, 30));
        when(cards.findAllBySource("PLUGGY")).thenReturn(List.of(card));
        when(bills.findAllByClosingDateBetween(month.atDay(1), month.atEndOfMonth())).thenReturn(List.of(bill));
        when(charges.findAllByBilledOnBetweenOrderByChargedOnDesc(month.atDay(1), month.atEndOfMonth()))
                .thenReturn(List.of(purchase));

        CreditCardResponse response = service(LocalDate.of(2026, 10, 2)).list(month).get(0);

        assertEquals(new BigDecimal("315.25"), response.billAmount());
        assertEquals("CLOSED", response.billStatus());
        assertEquals(LocalDate.of(2026, 9, 30), response.billClosingDate());
        assertEquals(LocalDate.of(2026, 10, 10), response.billDueDate());
        assertEquals(new BigDecimal("4579.50"), response.availableLimit());
        assertEquals(1, response.chargeCount());
        assertEquals("Mercado", response.charges().get(0).description());
    }

    @Test void shouldMarkBillAsOpenWhileItsClosingDateIsInTheFuture() {
        CreditCardBill bill = new CreditCardBill(card, "bill");
        bill.update(card, LocalDate.of(2026, 10, 10), LocalDate.of(2026, 9, 30), false, new BigDecimal("80.00"));
        when(cards.findAllBySource("PLUGGY")).thenReturn(List.of(card));
        when(bills.findAllByClosingDateBetween(month.atDay(1), month.atEndOfMonth())).thenReturn(List.of(bill));

        assertEquals("OPEN", service(LocalDate.of(2026, 9, 15)).list(month).get(0).billStatus());
    }

    @Test void shouldSumPendingPurchasesWhenTheInstitutionHasNotReturnedTheBillYet() {
        when(cards.findAllBySource("PLUGGY")).thenReturn(List.of(card));
        when(charges.findAllByBilledOnBetweenOrderByChargedOnDesc(month.atDay(1), month.atEndOfMonth()))
                .thenReturn(List.of(
                        CreditCardCharge.imported(card, "a", "Padaria", new BigDecimal("10.50"),
                                LocalDate.of(2026, 9, 2), LocalDate.of(2026, 9, 28)),
                        CreditCardCharge.imported(card, "b", "Farmácia", new BigDecimal("20.00"),
                                LocalDate.of(2026, 9, 5), LocalDate.of(2026, 9, 28))));

        CreditCardResponse response = service(LocalDate.of(2026, 9, 10)).list(month).get(0);

        assertEquals(new BigDecimal("30.50"), response.billAmount());
        assertEquals("PENDING", response.billStatus());
        assertEquals(LocalDate.of(2026, 9, 28), response.billClosingDate());
        assertTrue(response.billClosingEstimated());
        assertEquals(2, response.chargeCount());
    }

    @Test void shouldExposeHowFreshTheInstitutionDataIs() {
        java.time.Instant updated = java.time.Instant.parse("2026-10-12T00:08:15Z");
        card.updateImported("Mastercard", "Banco", new BigDecimal("5000.00"), BigDecimal.ZERO, new BigDecimal("4000"),
                "external", "item", updated);
        when(cards.findAllBySource("PLUGGY")).thenReturn(List.of(card));
        when(charges.latestListedPurchase(card.getId(), LocalDate.of(2026, 10, 17))).thenReturn(LocalDate.of(2026, 10, 8));

        CreditCardResponse response = service(LocalDate.of(2026, 10, 17)).list(YearMonth.of(2026, 10)).get(0);

        assertEquals(updated, response.sourceUpdatedAt());
        assertEquals(LocalDate.of(2026, 10, 8), response.latestPurchaseOn());
    }

    @Test void shouldListOnlySynchronizedCards() {
        when(cards.findAllBySource("PLUGGY")).thenReturn(List.of());

        assertEquals(List.of(), service(LocalDate.of(2026, 9, 10)).list(month));
    }

    @Test void shouldFallBackToPurchasesWhenTheReportedTotalIsNearZero() {
        CreditCardBill bill = new CreditCardBill(card, "bill");
        bill.update(card, LocalDate.of(2026, 10, 10), LocalDate.of(2026, 9, 30), false, new BigDecimal("0.0028"));
        CreditCardCharge purchase = CreditCardCharge.imported(card, "charge", "Mercado", new BigDecimal("405.50"),
                LocalDate.of(2026, 9, 12), LocalDate.of(2026, 9, 30));
        CreditCardCharge installment = CreditCardCharge.imported(card, "projected:x:5", "Casas 5/9", new BigDecimal("133.33"),
                LocalDate.of(2026, 9, 10), LocalDate.of(2026, 9, 30));
        installment.updateImported("Casas 5/9", new BigDecimal("133.33"), LocalDate.of(2026, 9, 10),
                LocalDate.of(2026, 9, 30), 5, 9, true);
        when(cards.findAllBySource("PLUGGY")).thenReturn(List.of(card));
        when(bills.findAllByClosingDateBetween(month.atDay(1), month.atEndOfMonth())).thenReturn(List.of(bill));
        when(charges.findAllByBilledOnBetweenOrderByChargedOnDesc(month.atDay(1), month.atEndOfMonth()))
                .thenReturn(List.of(purchase, installment));

        CreditCardResponse response = service(LocalDate.of(2026, 10, 2)).list(month).get(0);

        assertEquals(new BigDecimal("538.83"), response.billAmount());
        assertTrue(response.billAmountEstimated());
        assertEquals("CLOSED", response.billStatus());
        assertTrue(response.charges().get(1).projected());
        assertEquals(5, response.charges().get(1).installmentNumber());
    }
}
