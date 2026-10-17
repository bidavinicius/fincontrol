package br.com.fincontrol.planning;

import br.com.fincontrol.creditcard.CreditCardRepository;
import br.com.fincontrol.transaction.TransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class PlannedEntryServiceTest {
    @Test void shouldRejectCardLinkOnPlannedIncome() {
        PlannedEntryService service = new PlannedEntryService(mock(PlannedEntryRepository.class), mock(CreditCardRepository.class));
        PlannedEntryRequest request = new PlannedEntryRequest("Salário", BigDecimal.ONE, TransactionType.INCOME,
                LocalDate.of(2026, 9, 1), UUID.randomUUID(), false);
        assertThrows(IllegalArgumentException.class, () -> service.create(request));
    }

    @Test void shouldRequireCardWhenDeductingBill() {
        PlannedEntryService service = new PlannedEntryService(mock(PlannedEntryRepository.class), mock(CreditCardRepository.class));
        PlannedEntryRequest request = new PlannedEntryRequest("Assinatura", BigDecimal.ONE, TransactionType.EXPENSE,
                LocalDate.of(2026, 9, 1), null, true);
        assertThrows(IllegalArgumentException.class, () -> service.create(request));
    }
}
