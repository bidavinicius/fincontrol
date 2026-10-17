package br.com.fincontrol.transaction;

import br.com.fincontrol.account.Account;
import br.com.fincontrol.account.AccountRepository;
import br.com.fincontrol.account.AccountType;
import br.com.fincontrol.category.Category;
import br.com.fincontrol.category.CategoryRepository;
import br.com.fincontrol.category.CategoryType;
import br.com.fincontrol.category.CategoryRuleService;
import br.com.fincontrol.creditcard.CreditCardRepository;
import br.com.fincontrol.creditcard.CreditCard;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

class TransactionServiceTest {

    private final FinancialTransactionRepository transactionRepository = mock(FinancialTransactionRepository.class);
    private final AccountRepository accountRepository = mock(AccountRepository.class);
    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final CreditCardRepository cardRepository = mock(CreditCardRepository.class);
    private final CategoryRuleService rules = mock(CategoryRuleService.class);
    private final TransactionService service = new TransactionService(
            transactionRepository, accountRepository, categoryRepository, cardRepository, rules);

    @Test
    void shouldUpdateTransaction() {
        UUID transactionId = UUID.randomUUID();
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, BigDecimal.ZERO);
        Category category = new Category("Mercado", CategoryType.EXPENSE, "#111111");
        FinancialTransaction transaction = new FinancialTransaction(
                account, category, "Compra", new BigDecimal("10.00"), TransactionType.EXPENSE,
                LocalDate.of(2026, 9, 1), TransactionSource.MANUAL, null
        );
        when(transactionRepository.findById(transactionId)).thenReturn(Optional.of(transaction));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));

        TransactionResponse response = service.update(transactionId, new TransactionRequest(
                account.getId(), category.getId(), "Mercado", new BigDecimal("25.50"),
                TransactionType.EXPENSE, LocalDate.of(2026, 9, 2)
        ));

        assertEquals("Mercado", response.description());
        assertEquals(new BigDecimal("25.50"), response.amount());
        assertEquals(LocalDate.of(2026, 9, 2), response.occurredOn());
    }

    @Test
    void shouldAllowManualTransactionsInImportedAccountsWithoutChangingProviderBalance() {
        Account account = new Account("Importada", "Banco", AccountType.CHECKING, BigDecimal.TEN);
        account.markImported(UUID.randomUUID().toString());
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        TransactionRequest request = new TransactionRequest(account.getId(), null, "Compra", BigDecimal.ONE,
                TransactionType.EXPENSE, LocalDate.of(2026, 9, 3));
        when(transactionRepository.save(any(FinancialTransaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TransactionResponse response = service.create(request);

        assertEquals(account.getId(), response.accountId());
        assertEquals(PaymentMethod.DEBIT, response.paymentMethod());
    }

    @Test
    void shouldPlaceCreditCardPurchaseInInvoiceMonthFromClosingDay() {
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, BigDecimal.ZERO);
        CreditCard card = CreditCard.legacyManual("Cartão", "Banco", new BigDecimal("1000.00"), 25);
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(cardRepository.findById(card.getId())).thenReturn(Optional.of(card));
        when(transactionRepository.save(any(FinancialTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransactionResponse response = service.create(new TransactionRequest(
                account.getId(), null, "Compra após fechamento", new BigDecimal("50.00"),
                TransactionType.EXPENSE, LocalDate.of(2026, 9, 26), false,
                TransactionRecurrence.NONE, null, PaymentMethod.CREDIT, card.getId(), null));

        assertEquals(LocalDate.of(2026, 10, 25), response.occurredOn());
        assertEquals(LocalDate.of(2026, 9, 26), response.chargedOn());
        assertEquals(card.getId(), response.creditCardId());
    }

    @Test
    void shouldAllowClassificationAndCategoryChangesOnImportedTransactions() {
        Account account = new Account("Importada", "Banco", AccountType.CHECKING, BigDecimal.TEN);
        account.markImported(UUID.randomUUID().toString());
        Category category = new Category("Mercado", CategoryType.EXPENSE, "#111111");
        Category incomeCategory = new Category("Estorno", CategoryType.INCOME, "#228866");
        LocalDate date = LocalDate.of(2026, 9, 3);
        FinancialTransaction transaction = new FinancialTransaction(account, null, "Compra", BigDecimal.ONE,
                TransactionType.EXPENSE, date, TransactionSource.PLUGGY, UUID.randomUUID().toString());
        when(transactionRepository.findById(transaction.getId())).thenReturn(Optional.of(transaction));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        service.update(transaction.getId(), new TransactionRequest(account.getId(), category.getId(), "Compra",
                BigDecimal.ONE, TransactionType.EXPENSE, date));
        assertEquals(category, transaction.getCategory());
        when(categoryRepository.findById(incomeCategory.getId())).thenReturn(Optional.of(incomeCategory));
        TransactionResponse corrected = service.update(transaction.getId(), new TransactionRequest(
                account.getId(), incomeCategory.getId(), "Compra", BigDecimal.ONE,
                TransactionType.INCOME, date));
        assertEquals(TransactionType.INCOME, corrected.type());
        assertEquals(PaymentMethod.NONE, corrected.paymentMethod());
        assertEquals(true, transaction.isTypeManuallyAdjusted());
        assertThrows(IllegalArgumentException.class, () -> service.update(transaction.getId(),
                new TransactionRequest(account.getId(), incomeCategory.getId(), "Compra", BigDecimal.TEN,
                        TransactionType.INCOME, date)));
        assertEquals(BigDecimal.ONE, transaction.getAmount());
    }

    @Test
    void shouldAssimilateImportedCreditExpenseToScheduledExpense() {
        Account account = new Account("Importada", "Banco", AccountType.CHECKING, BigDecimal.TEN);
        account.markImported("account");
        LocalDate date = LocalDate.of(2026, 9, 3);
        FinancialTransaction imported = new FinancialTransaction(account, null, "STREAMING XYZ",
                new BigDecimal("39.90"), TransactionType.EXPENSE, date, TransactionSource.PLUGGY, "charge");
        FinancialTransaction scheduled = new FinancialTransaction(account, null, "Streaming",
                new BigDecimal("39.90"), TransactionType.EXPENSE, date, TransactionSource.MANUAL, null);
        scheduled.configurePlanning(true, TransactionRecurrence.MONTHLY,
                LocalDate.of(2027, 9, 3), PaymentMethod.CREDIT, null);
        when(transactionRepository.findById(imported.getId())).thenReturn(Optional.of(imported));
        when(transactionRepository.findById(scheduled.getId())).thenReturn(Optional.of(scheduled));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));

        TransactionResponse response = service.update(imported.getId(), new TransactionRequest(
                account.getId(), null, "STREAMING XYZ", new BigDecimal("39.90"),
                TransactionType.EXPENSE, date, false, TransactionRecurrence.NONE,
                null, PaymentMethod.CREDIT, null, scheduled.getId()));

        assertEquals(PaymentMethod.CREDIT, response.paymentMethod());
        assertEquals(scheduled.getId(), response.matchedScheduledTransactionId());
        assertEquals("STREAMING XYZ", scheduled.getAutoMatchDescription());
        assertEquals(new BigDecimal("39.90"), scheduled.getAutoMatchAmount());
    }

    @Test
    void shouldStopGeneratingOccurrencesAfterRecurrenceEndDate() {
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, BigDecimal.ZERO);
        FinancialTransaction scheduled = new FinancialTransaction(account, null, "Mensalidade", BigDecimal.TEN,
                TransactionType.EXPENSE, LocalDate.of(2026, 1, 15), TransactionSource.MANUAL, null);
        scheduled.configurePlanning(true, TransactionRecurrence.MONTHLY,
                LocalDate.of(2026, 3, 15), PaymentMethod.CREDIT, null);
        LocalDate start = LocalDate.of(2026, 2, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);
        when(transactionRepository.findAllByOccurredOnBetweenOrderByOccurredOnDesc(start, end))
                .thenReturn(List.of());
        when(transactionRepository.findAllByScheduledTrueAndOccurredOnLessThanEqualOrderByOccurredOnDesc(end))
                .thenReturn(List.of(scheduled));

        List<TransactionResponse> occurrences = service.list(start, end);

        assertEquals(List.of(LocalDate.of(2026, 3, 15), LocalDate.of(2026, 2, 15)),
                occurrences.stream().map(TransactionResponse::occurredOn).toList());
    }

    @Test
    void shouldCalculateEachRecurringCardInvoiceFromPurchaseDay() {
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, BigDecimal.ZERO);
        CreditCard card = CreditCard.legacyManual("Cartão", "Banco", new BigDecimal("1000.00"), 25);
        FinancialTransaction scheduled = new FinancialTransaction(account, null, "Assinatura", BigDecimal.TEN,
                TransactionType.EXPENSE, LocalDate.of(2026, 10, 25), TransactionSource.MANUAL, null);
        scheduled.assignBillingDate(LocalDate.of(2026, 9, 26), LocalDate.of(2026, 10, 25));
        scheduled.configurePlanning(true, TransactionRecurrence.MONTHLY,
                LocalDate.of(2026, 11, 26), PaymentMethod.CREDIT, card);
        LocalDate start = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 30);
        when(transactionRepository.findAllByOccurredOnBetweenOrderByOccurredOnDesc(start, end))
                .thenReturn(List.of());
        when(transactionRepository.findAllByScheduledTrueAndOccurredOnLessThanEqualOrderByOccurredOnDesc(end))
                .thenReturn(List.of(scheduled));

        TransactionResponse occurrence = service.list(start, end).get(0);

        assertEquals(LocalDate.of(2026, 11, 25), occurrence.occurredOn());
        assertEquals(LocalDate.of(2026, 10, 26), occurrence.chargedOn());
    }

    @Test
    void shouldRejectManualDeletionOfImportedTransactions() {
        Account account = new Account("Importada", "Banco", AccountType.CHECKING, BigDecimal.TEN);
        FinancialTransaction transaction = new FinancialTransaction(account, null, "Compra", BigDecimal.ONE,
                TransactionType.EXPENSE, LocalDate.of(2026, 9, 3), TransactionSource.PLUGGY, UUID.randomUUID().toString());
        when(transactionRepository.findById(transaction.getId())).thenReturn(Optional.of(transaction));
        assertThrows(IllegalArgumentException.class, () -> service.delete(transaction.getId()));
        verify(transactionRepository, never()).delete(transaction);
    }
}
