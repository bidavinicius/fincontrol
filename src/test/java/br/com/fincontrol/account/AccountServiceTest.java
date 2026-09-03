package br.com.fincontrol.account;

import br.com.fincontrol.transaction.FinancialTransactionRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AccountServiceTest {

    private final AccountRepository accountRepository = mock(AccountRepository.class);
    private final FinancialTransactionRepository transactionRepository = mock(FinancialTransactionRepository.class);
    private final AccountService service = new AccountService(accountRepository, transactionRepository);

    @Test
    void shouldCalculateBalanceFromOpeningBalanceAndTransactions() {
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, new BigDecimal("1000.00"));
        when(accountRepository.findAll()).thenReturn(List.of(account));
        when(transactionRepository.calculateTransactionBalance(account.getId())).thenReturn(new BigDecimal("-149.90"));

        AccountResponse response = service.list().get(0);

        assertEquals(new BigDecimal("850.10"), response.currentBalance());
    }

    @Test
    void shouldRejectDeletingAccountWithTransactions() {
        UUID id = UUID.randomUUID();
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, BigDecimal.ZERO);
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));
        when(transactionRepository.existsByAccountId(id)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.delete(id));
    }
}
