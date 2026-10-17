package br.com.fincontrol.planning;

import br.com.fincontrol.account.AccountResponse;
import br.com.fincontrol.account.AccountService;
import br.com.fincontrol.account.AccountType;
import br.com.fincontrol.creditcard.CreditCardResponse;
import br.com.fincontrol.creditcard.CreditCardService;
import br.com.fincontrol.transaction.PaymentMethod;
import br.com.fincontrol.transaction.TransactionResponse;
import br.com.fincontrol.transaction.TransactionService;
import br.com.fincontrol.transaction.TransactionType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class PlanningService {
    private static final BigDecimal YELLOW_THRESHOLD = new BigDecimal("0.70");
    private static final BigDecimal RED_THRESHOLD = new BigDecimal("0.75");

    private final TransactionService transactions;
    private final AccountService accounts;
    private final CreditCardService creditCards;
    private final Clock clock;

    @Autowired
    public PlanningService(TransactionService transactions, AccountService accounts, CreditCardService creditCards) {
        this(transactions, accounts, creditCards, Clock.system(ZoneId.of("America/Sao_Paulo")));
    }

    PlanningService(TransactionService transactions, AccountService accounts, CreditCardService creditCards,
                    Clock clock) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.creditCards = creditCards;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PlanningSummary summary(YearMonth month, AccountType ignoredAccountType, UUID ignoredAccountId) {
        List<AccountResponse> checkingAccounts = accounts.list().stream()
                .filter(account -> account.type() == AccountType.CHECKING)
                .toList();
        Set<UUID> checkingAccountIds = checkingAccounts.stream()
                .map(AccountResponse::id).collect(Collectors.toSet());
        List<TransactionResponse> monthTransactions = transactions.list(month.atDay(1), month.atEndOfMonth())
                .stream().filter(transaction -> checkingAccountIds.contains(transaction.accountId())).toList();

        BigDecimal plannedIncome = sum(monthTransactions, true, TransactionType.INCOME, null);
        BigDecimal plannedExpenses = sum(monthTransactions, true, TransactionType.EXPENSE, null);
        List<CreditCardResponse> cards = creditCards.list(month);
        Set<UUID> syncedCardIds = cards.stream().map(CreditCardResponse::id).collect(Collectors.toSet());
        BigDecimal generalExpenses = generalCreditExpenses(monthTransactions, syncedCardIds);
        LocalDate today = LocalDate.now(clock);
        List<CardBillProjection> bills = cards.stream()
                .filter(card -> card.billAmount().signum() > 0)
                .map(card -> new CardBillProjection(card.id(), card.name(), card.institution(), card.billAmount(),
                        card.billStatus(), card.billClosingDate(), card.billClosingEstimated(), card.billDueDate(), card.chargeCount(),
                        !"CLOSED".equals(card.billStatus()) || card.billDueDate() == null
                                || !card.billDueDate().isBefore(today)))
                .toList();
        BigDecimal cardBills = bills.stream().map(CardBillProjection::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal unpaidCardBills = bills.stream().filter(CardBillProjection::awaitingPayment)
                .map(CardBillProjection::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal projectedCreditExpenses = generalExpenses.add(unpaidCardBills);

        BigDecimal currentBalance = checkingAccounts.stream()
                .map(AccountResponse::currentBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal spending = plannedExpenses.add(generalExpenses).add(cardBills);
        BigDecimal projectedFinal = currentBalance.add(plannedIncome)
                .subtract(plannedExpenses).subtract(projectedCreditExpenses);
        BigDecimal yellowLimit = plannedIncome.multiply(YELLOW_THRESHOLD);
        BigDecimal redLimit = plannedIncome.multiply(RED_THRESHOLD);
        SpendingAlert alert;
        BigDecimal percentage;
        BigDecimal untilYellow;
        BigDecimal untilRed;
        BigDecimal aboveRed;
        if (plannedIncome.signum() == 0) {
            alert = spending.signum() > 0 ? SpendingAlert.NO_INCOME : SpendingAlert.GREEN;
            percentage = null;
            untilYellow = null;
            untilRed = null;
            aboveRed = BigDecimal.ZERO;
        } else {
            percentage = spending.multiply(BigDecimal.valueOf(100))
                    .divide(plannedIncome, 2, RoundingMode.HALF_UP);
            untilYellow = positiveDifference(yellowLimit, spending);
            untilRed = positiveDifference(redLimit, spending);
            aboveRed = positiveDifference(spending, redLimit);
            alert = spending.compareTo(redLimit) >= 0 ? SpendingAlert.RED
                    : spending.compareTo(yellowLimit) >= 0 ? SpendingAlert.YELLOW : SpendingAlert.GREEN;
        }
        return new PlanningSummary(month, currentBalance, plannedIncome, plannedExpenses, generalExpenses,
                cardBills, bills,
                projectedCreditExpenses, projectedFinal, spending, percentage, alert,
                untilYellow, untilRed, aboveRed);
    }

    private BigDecimal sum(List<TransactionResponse> values, boolean scheduled, TransactionType type,
                           PaymentMethod paymentMethod) {
        return values.stream()
                .filter(transaction -> transaction.scheduled() == scheduled)
                .filter(transaction -> transaction.type() == type)
                .filter(transaction -> paymentMethod == null || transaction.paymentMethod() == paymentMethod)
                .map(TransactionResponse::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal positiveDifference(BigDecimal larger, BigDecimal smaller) {
        return larger.subtract(smaller).max(BigDecimal.ZERO);
    }

    // Credit purchases tied to a synchronized card are already part of that card's bill.
    private BigDecimal generalCreditExpenses(List<TransactionResponse> values, Set<UUID> syncedCardIds) {
        return values.stream()
                .filter(transaction -> !transaction.scheduled())
                .filter(transaction -> transaction.type() == TransactionType.EXPENSE)
                .filter(transaction -> transaction.paymentMethod() == PaymentMethod.CREDIT)
                .filter(transaction -> transaction.matchedScheduledTransactionId() == null)
                .filter(transaction -> transaction.creditCardId() == null
                        || !syncedCardIds.contains(transaction.creditCardId()))
                .map(TransactionResponse::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
