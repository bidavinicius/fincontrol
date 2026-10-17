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
        assertEquals(new BigDecimal("1000.00"), response.openingBalance());
    }

    @Test
    void shouldKeepOpeningBalanceWhenRenamingAccount() {
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, new BigDecimal("1000.00"));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(transactionRepository.calculateTransactionBalance(account.getId())).thenReturn(new BigDecimal("-149.90"));
        AccountResponse response = service.update(account.getId(), new AccountRequest(
                "Novo nome", "Banco", AccountType.CHECKING, new BigDecimal("1000.00")));
        assertEquals(new BigDecimal("850.10"), response.currentBalance());
        assertEquals(new BigDecimal("1000.00"), response.openingBalance());
        assertEquals("Novo nome", response.name());
    }

    @Test
    void shouldKeepCustomNameWhenImportedAccountIsSynchronizedAgain() {
        Account account = new Account("Conta do banco", "Banco", AccountType.CHECKING, new BigDecimal("100.00"));
        account.markImported("external-account");
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));

        AccountResponse renamed = service.update(account.getId(), new AccountRequest(
                "Conta principal", "Instituição alterada", AccountType.CHECKING, BigDecimal.ZERO));
        account.update("Novo nome do banco", "Banco atualizado", AccountType.CHECKING, new BigDecimal("250.00"));

        assertEquals("Conta principal", renamed.name());
        assertEquals("Conta principal", AccountResponse.from(account, account.getCurrentBalance()).name());
        assertEquals("Banco atualizado", account.getInstitution());
        assertEquals(new BigDecimal("250.00"), account.getCurrentBalance());
    }

    @Test
    void shouldRejectDeletingAccountWithTransactions() {
        UUID id = UUID.randomUUID();
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, BigDecimal.ZERO);
        when(accountRepository.findById(id)).thenReturn(Optional.of(account));
        when(transactionRepository.existsByAccountId(id)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.delete(id));
    }

    @Test
    void shouldHideAndRejectAccountsThatAreNotCheckingAccounts() {
        Account checking = new Account("Corrente", "Banco", AccountType.CHECKING, BigDecimal.ZERO);
        Account savings = new Account("Poupança", "Banco", AccountType.SAVINGS, BigDecimal.TEN);
        when(accountRepository.findAll()).thenReturn(List.of(checking, savings));
        when(transactionRepository.calculateTransactionBalance(checking.getId())).thenReturn(BigDecimal.ZERO);

        assertEquals(List.of(checking.getId()), service.list().stream().map(AccountResponse::id).toList());
        assertThrows(IllegalArgumentException.class, () -> service.create(new AccountRequest(
                "Nova poupança", "Banco", AccountType.SAVINGS, BigDecimal.ZERO)));
    }
}
