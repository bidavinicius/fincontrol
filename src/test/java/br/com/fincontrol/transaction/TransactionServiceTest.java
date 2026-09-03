package br.com.fincontrol.transaction;

import br.com.fincontrol.account.Account;
import br.com.fincontrol.account.AccountRepository;
import br.com.fincontrol.account.AccountType;
import br.com.fincontrol.category.Category;
import br.com.fincontrol.category.CategoryRepository;
import br.com.fincontrol.category.CategoryType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TransactionServiceTest {

    private final FinancialTransactionRepository transactionRepository = mock(FinancialTransactionRepository.class);
    private final AccountRepository accountRepository = mock(AccountRepository.class);
    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final TransactionService service = new TransactionService(transactionRepository, accountRepository, categoryRepository);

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
}
