package br.com.fincontrol.creditcard;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CardChargeMatchServiceTest {
    private final CardChargeMatchRepository matches = mock(CardChargeMatchRepository.class);
    private final CreditCardChargeRepository charges = mock(CreditCardChargeRepository.class);
    private final CreditCardRepository cards = mock(CreditCardRepository.class);
    private final CardChargeMatchService service = new CardChargeMatchService(matches, charges, cards);
    private final CreditCard card = card();

    private static CreditCard card() {
        CreditCard card = new CreditCard();
        card.updateImported("Mastercard", "Banco", BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, "ext", "item");
        return card;
    }

    private CreditCardCharge manual(String amount, LocalDate date) {
        return CreditCardCharge.manual(card, "Compra", new BigDecimal(amount), date, date.plusDays(20), null, null, null);
    }

    private CreditCardCharge imported(String id, String amount, LocalDate date) {
        return CreditCardCharge.imported(card, id, "MERCADO", new BigDecimal(amount), date, date.plusDays(20));
    }

    @Test void shouldProposeSameAmountWithinOneDayOnlyOnce() {
        CreditCardCharge typed = manual("45.90", LocalDate.of(2026, 10, 9));
        CreditCardCharge sameNextDay = imported("a", "45.90", LocalDate.of(2026, 10, 10));
        CreditCardCharge otherAmount = imported("b", "45.91", LocalDate.of(2026, 10, 9));
        CreditCardCharge farAway = imported("c", "45.90", LocalDate.of(2026, 10, 14));
        when(cards.findAllBySource("PLUGGY")).thenReturn(List.of(card));
        when(charges.findByCreditCardIdAndSource(card.getId(), "PLUGGY")).thenReturn(List.of(sameNextDay, otherAmount, farAway));
        when(charges.findByCreditCardIdAndSource(card.getId(), "MANUAL")).thenReturn(List.of(typed));

        assertEquals(1, service.proposeMatches());
        verify(matches).save(any(CardChargeMatch.class));

        when(matches.existsByManualChargeIdAndImportedChargeId(typed.getId(), sameNextDay.getId())).thenReturn(true);
        assertEquals(0, service.proposeMatches(), "an existing or rejected pair is not proposed again");
    }

    @Test void approvingDropsTheManualPurchaseAndRejectingKeepsBoth() {
        CreditCardCharge typed = manual("45.90", LocalDate.of(2026, 10, 9));
        CardChargeMatch match = new CardChargeMatch(typed, imported("a", "45.90", LocalDate.of(2026, 10, 9)));
        when(matches.findById(match.getId())).thenReturn(Optional.of(match));

        service.approve(match.getId());
        verify(charges).delete(typed);

        CardChargeMatch other = new CardChargeMatch(typed, imported("b", "45.90", LocalDate.of(2026, 10, 9)));
        when(matches.findById(other.getId())).thenReturn(Optional.of(other));
        service.reject(other.getId());
        assertEquals("REJECTED", other.getStatus());
        verify(charges, never()).delete(other.getImportedCharge());
        assertThrows(IllegalArgumentException.class, () -> service.reject(other.getId()));
        assertThrows(RuntimeException.class, () -> service.approve(UUID.randomUUID()));
    }
}
