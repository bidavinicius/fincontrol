package br.com.fincontrol.investment;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InvestmentServiceTest {
    private InvestmentRequest request(BigDecimal cost, BigDecimal current) {
        return new InvestmentRequest("CDB", "", "Banco", InvestmentType.FIXED_INCOME,
                BigDecimal.ONE, cost, current, LocalDate.of(2026,9,3));
    }

    @Test void shouldCalculateGainAndSimpleReturn() {
        InvestmentResponse response = InvestmentResponse.from(new Investment(request(new BigDecimal("1000"),new BigDecimal("1100"))));
        assertEquals(new BigDecimal("100"), response.gain());
        assertEquals(new BigDecimal("10.00"), response.returnPercentage());
    }

    @Test void shouldNotInventCostOrReturnWhenUnknown() {
        InvestmentResponse response = InvestmentResponse.from(new Investment(request(null,new BigDecimal("1100"))));
        assertNull(response.gain());
        assertNull(response.returnPercentage());
    }

    @Test void shouldAvoidDivisionByZero() {
        InvestmentResponse response = InvestmentResponse.from(new Investment(request(BigDecimal.ZERO,new BigDecimal("1100"))));
        assertNull(response.returnPercentage());
    }

    @Test void shouldUpdateAndDeleteManualPosition() {
        InvestmentRepository repository = mock(InvestmentRepository.class);
        Investment investment = new Investment(request(new BigDecimal("1000"),new BigDecimal("1100")));
        when(repository.findById(investment.getId())).thenReturn(Optional.of(investment));
        InvestmentService service = new InvestmentService(repository);
        assertEquals(new BigDecimal("-100"), service.update(investment.getId(),request(new BigDecimal("1000"),new BigDecimal("900"))).gain());
        service.delete(investment.getId());
        verify(repository).delete(investment);
    }

    @Test void shouldProtectImportedPosition() {
        InvestmentRepository repository = mock(InvestmentRepository.class);
        Investment investment = new Investment(request(null,new BigDecimal("1100")));
        investment.markImported("external", "item");
        when(repository.findById(investment.getId())).thenReturn(Optional.of(investment));
        InvestmentService service = new InvestmentService(repository);
        assertThrows(IllegalArgumentException.class, () -> service.delete(investment.getId()));
        assertThrows(IllegalArgumentException.class, () -> service.update(investment.getId(),request(null,BigDecimal.ONE)));
    }
}
