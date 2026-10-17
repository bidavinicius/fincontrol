package br.com.fincontrol.planning;

import br.com.fincontrol.account.AccountResponse;
import br.com.fincontrol.account.AccountService;
import br.com.fincontrol.account.AccountType;
import br.com.fincontrol.creditcard.CreditCardResponse;
import br.com.fincontrol.creditcard.CreditCardService;
import br.com.fincontrol.transaction.PaymentMethod;
import br.com.fincontrol.transaction.TransactionRecurrence;
import br.com.fincontrol.transaction.TransactionResponse;
import br.com.fincontrol.transaction.TransactionService;
import br.com.fincontrol.transaction.TransactionSource;
import br.com.fincontrol.transaction.TransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PlanningServiceTest {
    private final YearMonth month = YearMonth.of(2026, 9);
    private final UUID checkingAccountId = UUID.randomUUID();
    private final TransactionService transactions = mock(TransactionService.class);
    private final AccountService accounts = mock(AccountService.class);
    private final CreditCardService creditCards = mock(CreditCardService.class);
    private final ZoneId zone = ZoneId.of("America/Sao_Paulo");
    private final PlanningService service = new PlanningService(transactions, accounts, creditCards,
            Clock.fixed(LocalDate.of(2026, 9, 15).atStartOfDay(zone).toInstant(), zone));

    @Test
    void shouldCalculateProjectionFromUnifiedTransactionsAndIgnoreNonCheckingAccounts() {
        when(transactions.list(month.atDay(1), month.atEndOfMonth())).thenReturn(List.of(
                transaction("Salário", "1000", TransactionType.INCOME, true, PaymentMethod.NONE),
                transaction("Aluguel", "200", TransactionType.EXPENSE, true, PaymentMethod.DEBIT),
                transaction("Compra", "300", TransactionType.EXPENSE, false, PaymentMethod.CREDIT),
                transaction("Mercado", "100", TransactionType.EXPENSE, false, PaymentMethod.DEBIT),
                matchedTransaction("Assinatura", "50")
        ));
        when(accounts.list()).thenReturn(List.of(
                account("300", AccountType.CHECKING), account("10000", AccountType.INVESTMENT)));

        PlanningSummary summary = service.summary(month, null, null);

        assertEquals(new BigDecimal("300"), summary.currentAccountBalance());
        assertEquals(new BigDecimal("1000"), summary.plannedIncome());
        assertEquals(new BigDecimal("200"), summary.plannedExpenses());
        assertEquals(new BigDecimal("300"), summary.generalExpenses());
        assertEquals(new BigDecimal("300"), summary.projectedCreditExpenses());
        assertEquals(new BigDecimal("800"), summary.projectedFinalBalance());
        assertEquals(SpendingAlert.GREEN, summary.spendingAlert());
        assertEquals(new BigDecimal("200.00"), summary.amountUntilYellow());
    }

    @Test
    void shouldCountDebitAsSpendingWithoutSubtractingItAgainFromProjection() {
        when(transactions.list(month.atDay(1), month.atEndOfMonth())).thenReturn(List.of(
                transaction("Salário", "1000", TransactionType.INCOME, true, PaymentMethod.NONE),
                transaction("Débito já pago", "760", TransactionType.EXPENSE, false, PaymentMethod.DEBIT)
        ));
        when(accounts.list()).thenReturn(List.of(account("300", AccountType.CHECKING)));

        PlanningSummary summary = service.summary(month, AccountType.CHECKING, UUID.randomUUID());

        assertEquals(new BigDecimal("1300"), summary.projectedFinalBalance());
        assertEquals(BigDecimal.ZERO, summary.generalExpenses());
        assertEquals(SpendingAlert.GREEN, summary.spendingAlert());
        assertEquals(new BigDecimal("700.00"), summary.amountUntilYellow());
    }

    @Test
    void shouldCountCardBillAsExpenseOfItsClosingMonth() {
        when(transactions.list(month.atDay(1), month.atEndOfMonth())).thenReturn(List.of(
                transaction("Salário", "1000", TransactionType.INCOME, true, PaymentMethod.NONE)));
        when(accounts.list()).thenReturn(List.of(account("300", AccountType.CHECKING)));
        when(creditCards.list(month)).thenReturn(List.of(
                card("400", "CLOSED", LocalDate.of(2026, 9, 25)),
                card("100", "CLOSED", LocalDate.of(2026, 9, 5))));

        PlanningSummary summary = service.summary(month, null, null);

        assertEquals(new BigDecimal("500"), summary.cardBills());
        assertEquals(2, summary.cardBillItems().size());
        // The bill due on 09/05 was already paid from the checking balance; only the unpaid one is subtracted.
        assertEquals(new BigDecimal("400"), summary.projectedCreditExpenses());
        assertEquals(new BigDecimal("900"), summary.projectedFinalBalance());
        assertEquals(new BigDecimal("500"), summary.spendingTotal());
        assertEquals(new BigDecimal("50.00"), summary.spendingPercentage());
    }

    private CreditCardResponse card(String amount, String status, LocalDate dueDate) {
        return new CreditCardResponse(UUID.randomUUID(), "Cartão", "Banco", new BigDecimal("5000"),
                new BigDecimal("4000"), Instant.now(), new BigDecimal(amount), false, status, LocalDate.of(2026, 9, 1),
                false, dueDate, 1, List.of(), null, null);
    }

    private TransactionResponse transaction(String description, String amount, TransactionType type,
                                            boolean scheduled, PaymentMethod paymentMethod) {
        LocalDate date = LocalDate.of(2026, 9, 10);
        return new TransactionResponse(UUID.randomUUID(), checkingAccountId, null, description,
                new BigDecimal(amount), type, date, null, scheduled, TransactionRecurrence.NONE, null, paymentMethod,
                null, null, date, TransactionSource.MANUAL, Instant.now(), false, null, null);
    }

    private TransactionResponse matchedTransaction(String description, String amount) {
        LocalDate date = LocalDate.of(2026, 9, 10);
        return new TransactionResponse(UUID.randomUUID(), checkingAccountId, null, description,
                new BigDecimal(amount), TransactionType.EXPENSE, date, null, false, TransactionRecurrence.NONE,
                null, PaymentMethod.CREDIT, null, null, date, TransactionSource.PLUGGY, Instant.now(), false,
                UUID.randomUUID(), "Assinatura programada");
    }

    private AccountResponse account(String balance, AccountType type) {
        BigDecimal value = new BigDecimal(balance);
        return new AccountResponse(type == AccountType.CHECKING ? checkingAccountId : UUID.randomUUID(), "Conta", "Banco", type, value, value,
                "BRL", true, null, "MANUAL", null);
    }
}
