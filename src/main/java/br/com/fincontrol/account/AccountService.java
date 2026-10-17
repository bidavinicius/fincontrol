package br.com.fincontrol.account;

import br.com.fincontrol.shared.ResourceNotFoundException;
import br.com.fincontrol.transaction.FinancialTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    private final AccountRepository repository;
    private final FinancialTransactionRepository transactionRepository;

    public AccountService(AccountRepository repository, FinancialTransactionRepository transactionRepository) {
        this.repository = repository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public AccountResponse create(AccountRequest request) {
        requireChecking(request.type());
        Account account = new Account(
                request.name().trim(), request.institution().trim(), request.type(), request.currentBalance()
        );
        Account savedAccount = repository.save(account);
        return toResponse(savedAccount);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> list() {
        return repository.findAll().stream()
                .filter(account -> account.getType() == AccountType.CHECKING)
                .map(this::toResponse).toList();
    }

    @Transactional
    public AccountResponse update(UUID id, AccountRequest request) {
        Account account = findById(id);
        requireChecking(request.type());
        if (account.isImported()) {
            account.rename(request.name().trim());
        } else {
            account.update(request.name().trim(), request.institution().trim(), request.type(), request.currentBalance());
        }
        return toResponse(account);
    }

    @Transactional
    public void delete(UUID id) {
        Account account = findById(id);
        ensureManual(account);
        if (transactionRepository.existsByAccountId(id)) {
            throw new IllegalArgumentException("Não é possível excluir uma conta que possui transações");
        }
        repository.delete(account);
    }

    private Account findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
    }

    private AccountResponse toResponse(Account account) {
        if (account.isImported()) return AccountResponse.from(account, account.getCurrentBalance());
        BigDecimal transactionBalance = transactionRepository.calculateTransactionBalance(account.getId());
        return AccountResponse.from(account, account.getCurrentBalance().add(transactionBalance));
    }

    private void ensureManual(Account account) {
        if (account.isImported()) throw new IllegalArgumentException("Contas do Meu Pluggy são atualizadas pela sincronização.");
    }

    private void requireChecking(AccountType type) {
        if (type != AccountType.CHECKING) {
            throw new IllegalArgumentException("O FinControl considera somente contas correntes");
        }
    }
}
