package br.com.fincontrol.pluggy;

import br.com.fincontrol.account.AccountType;
import br.com.fincontrol.investment.InvestmentRequest;
import br.com.fincontrol.transaction.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PluggySnapshot(List<BankAccount> accounts, List<CreditCardData> creditCards, List<Position> investments,
        List<String> completeInvestmentItems, List<String> warnings, LocalDate historyStart) {
    public record BankAccount(String externalId, String name, String institution, AccountType type,
                              BigDecimal balance, List<Movement> movements) { }
    public record Movement(String externalId, String description, BigDecimal amount,
                           TransactionType type, LocalDate date) { }
    public record CreditCardData(String externalId, String itemId, String name, String institution,
                                 BigDecimal creditLimit, BigDecimal currentBill,
                                 BigDecimal availableCreditLimit, List<CardCharge> charges,
                                 List<CardBill> bills, java.time.Instant sourceUpdatedAt) {
        public CreditCardData(String externalId, String itemId, String name, String institution,
                              BigDecimal creditLimit, BigDecimal currentBill, BigDecimal availableCreditLimit,
                              List<CardCharge> charges, List<CardBill> bills) {
            this(externalId, itemId, name, institution, creditLimit, currentBill, availableCreditLimit, charges, bills, null);
        }
    }
    /**
     * A card purchase. installmentNumber/totalInstallments are set for installment purchases; projected is true
     * for an installment the institution has not listed (yet) and that was inferred from the previous ones.
     */
    public record CardCharge(String externalId, String description, BigDecimal amount,
                             LocalDate purchaseDate, LocalDate billedOn,
                             Integer installmentNumber, Integer totalInstallments, boolean projected) {
        public CardCharge(String externalId, String description, BigDecimal amount,
                          LocalDate purchaseDate, LocalDate billedOn) {
            this(externalId, description, amount, purchaseDate, billedOn, null, null, false);
        }
        public CardCharge withBilledOn(LocalDate date) {
            return new CardCharge(externalId, description, amount, purchaseDate, date,
                    installmentNumber, totalInstallments, projected);
        }
    }
    /** closingDate defines the month in which the bill counts as an expense. */
    public record CardBill(String externalId, LocalDate dueDate, LocalDate closingDate, boolean closingEstimated,
                           BigDecimal totalAmount) { }
    public record Position(String externalId, String itemId, InvestmentRequest data) { }
}
