package br.com.fincontrol.transaction;

import br.com.fincontrol.account.Account;
import br.com.fincontrol.account.AccountRepository;
import br.com.fincontrol.category.Category;
import br.com.fincontrol.category.CategoryRepository;
import br.com.fincontrol.category.CategoryRuleService;
import br.com.fincontrol.account.AccountType;
import br.com.fincontrol.creditcard.CreditCard;
import br.com.fincontrol.creditcard.CreditCardRepository;
import br.com.fincontrol.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.Locale;

@Service
public class TransactionService {

    private final FinancialTransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final CreditCardRepository cardRepository;
    private final CategoryRuleService rules;

    public TransactionService(FinancialTransactionRepository transactionRepository,
                              AccountRepository accountRepository,
                              CategoryRepository categoryRepository, CreditCardRepository cardRepository,
                              CategoryRuleService rules) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
        this.cardRepository = cardRepository;
        this.rules = rules;
    }

    @Transactional
    public TransactionResponse create(TransactionRequest request) {
        Account account = accountRepository.findById(request.accountId())
                .orElseThrow(() -> new ResourceNotFoundException("Conta não encontrada"));
        requireChecking(account);

        Category category = request.categoryId() == null ? null : categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));

        if (category != null && !category.getType().name().equals(request.type().name())) {
            throw new IllegalArgumentException("O tipo da categoria deve corresponder ao tipo da transação");
        }

        if (category == null) category = rules.match(request.description(), request.type());

        CreditCard card = findManualCard(request.creditCardId());
        LocalDate purchaseDate = request.occurredOn();
        LocalDate accountingDate = accountingDate(request, card);
        FinancialTransaction transaction = new FinancialTransaction(
                account, category, request.description().trim(), request.amount(), request.type(),
                accountingDate, TransactionSource.MANUAL, null
        );
        if (!accountingDate.equals(purchaseDate)) transaction.assignBillingDate(purchaseDate, accountingDate);
        transaction.configurePlanning(Boolean.TRUE.equals(request.scheduled()), request.recurrence(), request.recurrenceEndOn(),
                request.paymentMethod(), card);
        if (request.matchedScheduledTransactionId() != null) {
            throw new IllegalArgumentException("A assimilação está disponível apenas para lançamentos importados");
        }

        return TransactionResponse.from(transactionRepository.save(transaction));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> list(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) throw new IllegalArgumentException("A data inicial deve ser anterior à final");
        List<TransactionResponse> result = new ArrayList<>(transactionRepository
                .findAllByOccurredOnBetweenOrderByOccurredOnDesc(start, end)
                .stream().filter(transaction -> transaction.getAccount().getType() == AccountType.CHECKING)
                .map(TransactionResponse::from).toList());
        transactionRepository.findAllByScheduledTrueAndOccurredOnLessThanEqualOrderByOccurredOnDesc(end).stream()
                .filter(transaction -> transaction.getAccount().getType() == AccountType.CHECKING)
                .filter(transaction -> transaction.getRecurrence() != TransactionRecurrence.NONE)
                .forEach(transaction -> occurrences(transaction, start, end).forEach(occurrence ->
                        result.add(TransactionResponse.from(transaction, occurrence.billingDate(),
                                occurrence.purchaseDate(), true))));
        result.sort(Comparator.comparing(TransactionResponse::occurredOn).reversed()
                .thenComparing(TransactionResponse::description, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    @Transactional
    public TransactionResponse update(UUID id, TransactionRequest request) {
        FinancialTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transação não encontrada"));
        Account account = findAccount(request.accountId());
        requireChecking(account);
        if (transaction.getSource() == TransactionSource.PLUGGY) {
            if (!transaction.getAccount().getId().equals(request.accountId())
                    || !transaction.getDescription().equals(request.description().trim())
                    || transaction.getAmount().compareTo(request.amount()) != 0
                    || !transaction.getOccurredOn().equals(request.occurredOn())) {
                throw new IllegalArgumentException("Em lançamentos importados, apenas crédito/débito e categoria podem ser editados.");
            }
        }
        Category category = findCategory(request.categoryId());
        validateCategoryType(category, request.type());
        if (transaction.getSource() == TransactionSource.PLUGGY) {
            transaction.adjustImportedClassification(request.type(), category, request.paymentMethod(),
                    findScheduledExpense(request.matchedScheduledTransactionId()));
            return TransactionResponse.from(transaction);
        }
        if (request.matchedScheduledTransactionId() != null) {
            throw new IllegalArgumentException("A assimilação está disponível apenas para lançamentos importados");
        }
        CreditCard card = findManualCard(request.creditCardId());
        LocalDate accountingDate = accountingDate(request, card);
        transaction.update(account, category, request.description().trim(), request.amount(), request.type(), accountingDate);
        if (!accountingDate.equals(request.occurredOn())) {
            transaction.assignBillingDate(request.occurredOn(), accountingDate);
        } else {
            transaction.clearBillingDate();
        }
        transaction.configurePlanning(Boolean.TRUE.equals(request.scheduled()), request.recurrence(), request.recurrenceEndOn(),
                request.paymentMethod(), card);
        return TransactionResponse.from(transaction);
    }

    @Transactional
    public void delete(UUID id) {
        FinancialTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transação não encontrada"));
        if (transaction.getSource() == TransactionSource.PLUGGY) {
            throw new IllegalArgumentException("Lançamentos do Meu Pluggy são atualizados pela sincronização.");
        }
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

    private void requireChecking(Account account) {
        if (account.getType() != AccountType.CHECKING) {
            throw new IllegalArgumentException("Lançamentos são permitidos somente em contas correntes");
        }
    }

    private CreditCard findManualCard(UUID id) {
        if (id == null) return null;
        CreditCard card = cardRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cartão não encontrado"));
        if (card.isImported()) {
            throw new IllegalArgumentException("Use somente cartões cadastrados manualmente nos lançamentos");
        }
        return card;
    }

    private FinancialTransaction findScheduledExpense(UUID id) {
        if (id == null) return null;
        FinancialTransaction scheduled = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Despesa programada não encontrada"));
        if (!scheduled.isScheduled() || scheduled.getType() != TransactionType.EXPENSE
                || scheduled.getSource() != TransactionSource.MANUAL) {
            throw new IllegalArgumentException("Selecione uma despesa programada cadastrada manualmente");
        }
        return scheduled;
    }

    private LocalDate accountingDate(TransactionRequest request, CreditCard card) {
        boolean cardPurchase = request.type() == TransactionType.EXPENSE
                && request.paymentMethod() == PaymentMethod.CREDIT
                && card != null;
        return cardPurchase ? card.billingDate(request.occurredOn()) : request.occurredOn();
    }

    private record Occurrence(LocalDate purchaseDate, LocalDate billingDate) { }

    private List<Occurrence> occurrences(FinancialTransaction transaction, LocalDate start, LocalDate end) {
        List<Occurrence> dates = new ArrayList<>();
        LocalDate seriesStart = transaction.getChargedOn() == null
                ? transaction.getOccurredOn() : transaction.getChargedOn();
        LocalDate effectiveEnd = transaction.getRecurrenceEndOn() == null
                ? end : end.isBefore(transaction.getRecurrenceEndOn()) ? end : transaction.getRecurrenceEndOn();
        LocalDate searchStart = transaction.getCreditCard() == null ? start : start.minusMonths(1);
        if (searchStart.isAfter(effectiveEnd)) return dates;
        if (transaction.getRecurrence() == TransactionRecurrence.MONTHLY) {
            YearMonth first = YearMonth.from(searchStart);
            YearMonth last = YearMonth.from(effectiveEnd);
            for (long offset = 0; offset <= ChronoUnit.MONTHS.between(first, last); offset++) {
                YearMonth candidateMonth = first.plusMonths(offset);
                LocalDate candidate = candidateMonth.atDay(Math.min(seriesStart.getDayOfMonth(),
                        candidateMonth.lengthOfMonth()));
                addOccurrence(transaction, start, end, effectiveEnd, seriesStart, candidate, dates);
            }
        } else if (transaction.getRecurrence() == TransactionRecurrence.YEARLY) {
            for (int year = searchStart.getYear(); year <= effectiveEnd.getYear(); year++) {
                YearMonth candidateMonth = YearMonth.of(year, seriesStart.getMonth());
                LocalDate candidate = candidateMonth.atDay(Math.min(seriesStart.getDayOfMonth(),
                        candidateMonth.lengthOfMonth()));
                addOccurrence(transaction, start, end, effectiveEnd, seriesStart, candidate, dates);
            }
        }
        return dates;
    }

    private void addOccurrence(FinancialTransaction transaction, LocalDate start, LocalDate end,
                               LocalDate effectiveEnd, LocalDate seriesStart, LocalDate purchaseDate,
                               List<Occurrence> dates) {
        if (!purchaseDate.isAfter(seriesStart) || purchaseDate.isAfter(effectiveEnd)) return;
        LocalDate billingDate = transaction.getCreditCard() == null
                ? purchaseDate : transaction.getCreditCard().billingDate(purchaseDate);
        if (!billingDate.isBefore(start) && !billingDate.isAfter(end)) {
            dates.add(new Occurrence(purchaseDate, billingDate));
        }
    }
}
