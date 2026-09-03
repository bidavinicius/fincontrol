package br.com.fincontrol.transaction;

import br.com.fincontrol.account.Account;
import br.com.fincontrol.account.AccountRepository;
import br.com.fincontrol.category.Category;
import br.com.fincontrol.category.CategoryRepository;
import br.com.fincontrol.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class TransactionService {

    private final FinancialTransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;

    public TransactionService(FinancialTransactionRepository transactionRepository,
                              AccountRepository accountRepository,
                              CategoryRepository categoryRepository) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public TransactionResponse create(TransactionRequest request) {
        Account account = accountRepository.findById(request.accountId())
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));

        Category category = request.categoryId() == null ? null : categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));

        if (category != null && !category.getType().name().equals(request.type().name())) {
            throw new IllegalArgumentException("O tipo da categoria deve corresponder ao tipo da transação");
        }

        FinancialTransaction transaction = new FinancialTransaction(
                account, category, request.description().trim(), request.amount(), request.type(),
                request.occurredOn(), TransactionSource.MANUAL, null
        );

        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> list(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) throw new IllegalArgumentException("A data inicial deve ser anterior à final");
        return transactionRepository.findAllByOccurredOnBetweenOrderByOccurredOnDesc(start, end)
                .stream().map(TransactionResponse::from).toList();
    }

    @Transactional
    public TransactionResponse update(UUID id, TransactionRequest request) {
        FinancialTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transação não encontrada"));
        Account account = findAccount(request.accountId());
        Category category = findCategory(request.categoryId());
        validateCategoryType(category, request.type());
        transaction.update(account, category, request.description().trim(), request.amount(), request.type(), request.occurredOn());
        return TransactionResponse.from(transaction);
    }

    @Transactional
    public void delete(UUID id) {
        FinancialTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transação não encontrada"));
        transactionRepository.delete(transaction);
    }

    private Account findAccount(UUID id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
    }

    private Category findCategory(UUID id) {
        return id == null ? null : categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));
    }

    private void validateCategoryType(Category category, TransactionType type) {
        if (category != null && !category.getType().name().equals(type.name())) {
            throw new IllegalArgumentException("O tipo da categoria deve corresponder ao tipo da transação");
        }
    }
}
