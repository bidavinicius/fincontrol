package br.com.fincontrol.pluggy;

import br.com.fincontrol.account.*;
import br.com.fincontrol.investment.*;
import br.com.fincontrol.transaction.*;
import br.com.fincontrol.category.CategoryRuleService;
import br.com.fincontrol.creditcard.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class PluggyImportService {
    private final AccountRepository accounts;
    private final FinancialTransactionRepository transactions;
    private final InvestmentRepository investments;
    private final CreditCardRepository creditCards;
    private final CreditCardChargeRepository cardCharges;
    private final CreditCardBillRepository cardBills;
    private final CategoryRuleService rules;

    public PluggyImportService(AccountRepository accounts, FinancialTransactionRepository transactions,
                               InvestmentRepository investments, CreditCardRepository creditCards,
                               CreditCardChargeRepository cardCharges, CreditCardBillRepository cardBills,
                               CategoryRuleService rules) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.investments = investments;
        this.creditCards = creditCards;
        this.cardCharges = cardCharges;
        this.cardBills = cardBills;
        this.rules = rules;
    }

    public record Result(int accounts, int transactions, int creditCards, int cardCharges, int cardBills,
                         int investments, int removed, List<String> warnings) { }

    // All remote pages are fetched before opening this transaction. Failures roll back the entire import.
    @Transactional
    public Result apply(PluggySnapshot snapshot) {
        var matchingRules = rules.rulesForMatching();
        int importedAccountCount = 0;
        int movementCount = 0;
        int removed = 0;
        for (PluggySnapshot.BankAccount data : snapshot.accounts()) {
            if (data.type() != AccountType.CHECKING) continue;
            importedAccountCount++;
            Account account = accounts.findBySourceAndExternalId("PLUGGY", data.externalId())
                    .orElseGet(() -> new Account(data.name(), data.institution(), data.type(), data.balance()));
            account.update(data.name(), data.institution(), data.type(), data.balance());
            account.markImported(data.externalId());
            accounts.save(account);
            Set<String> seen = new HashSet<>();
            for (PluggySnapshot.Movement movement : data.movements()) {
                if (!seen.add(movement.externalId())) continue;
                FinancialTransaction transaction = transactions.findBySourceAndExternalId(TransactionSource.PLUGGY, movement.externalId())
                        .orElseGet(() -> new FinancialTransaction(account, null, movement.description(), movement.amount(),
                                movement.type(), movement.date(), TransactionSource.PLUGGY, movement.externalId()));
                TransactionType effectiveType = transaction.isTypeManuallyAdjusted()
                        ? transaction.getType() : movement.type();
                var category = transaction.getCategory();
                if (category != null && !category.getType().name().equals(effectiveType.name())) category = null;
                if (category == null) category = CategoryRuleService.match(matchingRules, movement.description(), effectiveType);
                transaction.refreshImported(account, category, movement.description(), movement.amount(),
                        movement.type(), movement.date());
                if (transaction.getType() == TransactionType.EXPENSE
                        && !transaction.isPaymentMethodManuallyAdjusted()
                        && transaction.getMatchedScheduledTransaction() == null) {
                    transactions.findFirstByScheduledTrueAndTypeAndAutoMatchDescriptionAndAutoMatchAmount(
                                    TransactionType.EXPENSE,
                                    FinancialTransaction.normalizeMatchDescription(movement.description()),
                                    movement.amount())
                            .ifPresent(transaction::applyAutomaticMatch);
                }
                transactions.save(transaction);
                movementCount++;
            }
            // Only reconcile provider-owned rows inside the completely fetched window; keep older history.
            for (FinancialTransaction previous : transactions.findByAccountIdAndSourceAndOccurredOnGreaterThanEqual(
                    account.getId(), TransactionSource.PLUGGY, snapshot.historyStart())) {
                if (!seen.contains(previous.getExternalId())) {
                    transactions.delete(previous);
                    removed++;
                }
            }
        }
        int importedCardCharges = 0;
        int importedCardBills = 0;
        for (PluggySnapshot.CreditCardData data : snapshot.creditCards()) {
            CreditCard card = creditCards.findBySourceAndExternalId("PLUGGY", data.externalId())
                    .orElseGet(CreditCard::new);
            card.updateImported(data.name(), data.institution(), data.creditLimit(), data.currentBill(),
                    data.availableCreditLimit(), data.externalId(), data.itemId(), data.sourceUpdatedAt());
            creditCards.save(card);
            Set<String> seen = new HashSet<>();
            for (PluggySnapshot.CardCharge dataCharge : data.charges()) {
                if (!seen.add(dataCharge.externalId())) continue;
                CreditCardCharge charge = cardCharges.findBySourceAndExternalId("PLUGGY", dataCharge.externalId())
                        .orElseGet(() -> CreditCardCharge.imported(card, dataCharge.externalId(), dataCharge.description(),
                                dataCharge.amount(), dataCharge.purchaseDate(), dataCharge.billedOn()));
                charge.updateImported(dataCharge.description(), dataCharge.amount(), dataCharge.purchaseDate(), dataCharge.billedOn(),
                        dataCharge.installmentNumber(), dataCharge.totalInstallments(), dataCharge.projected());
                cardCharges.save(charge);
                importedCardCharges++;
            }
            for (CreditCardCharge previous : cardCharges.findByCreditCardIdAndSourceAndBilledOnGreaterThanEqual(
                    card.getId(), "PLUGGY", snapshot.historyStart())) {
                if (!seen.contains(previous.getExternalId())) {
                    cardCharges.delete(previous);
                    removed++;
                }
            }
            Set<String> seenBills = new HashSet<>();
            for (PluggySnapshot.CardBill dataBill : data.bills()) {
                if (!seenBills.add(dataBill.externalId())) continue;
                CreditCardBill bill = cardBills.findByExternalId(dataBill.externalId())
                        .orElseGet(() -> new CreditCardBill(card, dataBill.externalId()));
                bill.update(card, dataBill.dueDate(), dataBill.closingDate(), dataBill.closingEstimated(),
                        dataBill.totalAmount());
                cardBills.save(bill);
                importedCardBills++;
            }
            for (CreditCardBill previous : cardBills.findByCreditCardId(card.getId())) {
                if (!seenBills.contains(previous.getExternalId())) {
                    cardBills.delete(previous);
                    removed++;
                }
            }
        }
        for (PluggySnapshot.Position data : snapshot.investments()) {
            Investment position = investments.findBySourceAndExternalId("PLUGGY", data.externalId())
                    .orElseGet(() -> new Investment(data.data()));
            position.update(data.data());
            position.markImported(data.externalId(), data.itemId());
            investments.save(position);
        }
        for (String itemId : snapshot.completeInvestmentItems()) {
            Set<String> seen = new HashSet<>();
            snapshot.investments().stream().filter(p -> p.itemId().equals(itemId)).forEach(p -> seen.add(p.externalId()));
            for (Investment previous : investments.findBySourceAndItemId("PLUGGY", itemId)) {
                if (!seen.contains(previous.getExternalId())) {
                    investments.delete(previous);
                    removed++;
                }
            }
        }
        return new Result(importedAccountCount, movementCount, snapshot.creditCards().size(),
                importedCardCharges, importedCardBills, snapshot.investments().size(), removed, snapshot.warnings());
    }
}
