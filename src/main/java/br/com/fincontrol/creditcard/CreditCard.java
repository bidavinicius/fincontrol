package br.com.fincontrol.creditcard;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

@Entity
@Table(name = "credit_cards")
public class CreditCard {
    @Id private UUID id;
    @Column(nullable = false, length = 100) private String name;
    @Column(nullable = false, length = 100) private String institution;
    @Column(name = "credit_limit", nullable = false, precision = 19, scale = 2) private BigDecimal creditLimit;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(nullable = false, length = 20) private String source = "MANUAL";
    @Column(name = "external_id", length = 150) private String externalId;
    @Column(name = "item_id", length = 150) private String itemId;
    @Column(name = "current_bill", precision = 19, scale = 2) private BigDecimal currentBill;
    @Column(name = "available_credit_limit", precision = 19, scale = 2) private BigDecimal availableCreditLimit;
    @Column(name = "synced_at") private Instant syncedAt;
    @Column(name = "source_updated_at") private Instant sourceUpdatedAt;
    @Column(name = "closing_day") private Integer closingDay;
    @Column(name = "cycle_configured", nullable = false) private boolean cycleConfigured;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "linked_imported_card_id") private CreditCard linkedImportedCard;

    /** Cards are created only by the Meu Pluggy synchronization; see {@link #updateImported}. */
    public CreditCard() {
        id = UUID.randomUUID();
    }

    @PrePersist void prePersist() { if (createdAt == null) createdAt = Instant.now(); }

    /**
     * Cards registered manually before the Meu Pluggy cards became the source of truth. They can no longer be
     * created through the API, but existing rows keep their closing-day cycle for old transactions.
     */
    public static CreditCard legacyManual(String name, String institution, BigDecimal creditLimit, int closingDay) {
        CreditCard card = new CreditCard();
        card.name = name;
        card.institution = institution;
        card.creditLimit = creditLimit;
        card.closingDay = closingDay;
        card.cycleConfigured = true;
        return card;
    }

    public void updateImported(String name, String institution, BigDecimal creditLimit,
                               BigDecimal currentBill, BigDecimal availableCreditLimit,
                               String externalId, String itemId) {
        updateImported(name, institution, creditLimit, currentBill, availableCreditLimit, externalId, itemId, null);
    }

    public void updateImported(String name, String institution, BigDecimal creditLimit,
                               BigDecimal currentBill, BigDecimal availableCreditLimit,
                               String externalId, String itemId, Instant sourceUpdatedAt) {
        this.sourceUpdatedAt = sourceUpdatedAt;
        this.name = name;
        this.institution = institution;
        this.creditLimit = creditLimit;
        this.currentBill = currentBill;
        this.availableCreditLimit = availableCreditLimit;
        this.externalId = externalId;
        this.itemId = itemId;
        this.source = "PLUGGY";
        this.syncedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getInstitution() { return institution; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public Instant getCreatedAt() { return createdAt; }
    public String getSource() { return source; }
    public String getExternalId() { return externalId; }
    public String getItemId() { return itemId; }
    public BigDecimal getCurrentBill() { return currentBill; }
    public BigDecimal getAvailableCreditLimit() { return availableCreditLimit; }
    public Instant getSyncedAt() { return syncedAt; }
    public Instant getSourceUpdatedAt() { return sourceUpdatedAt; }
    public Integer getClosingDay() { return closingDay; }
    public boolean isCycleConfigured() { return cycleConfigured; }
    public CreditCard getLinkedImportedCard() { return linkedImportedCard; }
    public boolean isImported() { return "PLUGGY".equals(source); }

    public LocalDate billingDate(LocalDate purchaseDate) {
        if (!cycleConfigured || closingDay == null) return purchaseDate;
        YearMonth purchaseMonth = YearMonth.from(purchaseDate);
        int closeInPurchaseMonth = Math.min(closingDay, purchaseMonth.lengthOfMonth());
        YearMonth billMonth = purchaseDate.getDayOfMonth() <= closeInPurchaseMonth
                ? purchaseMonth : purchaseMonth.plusMonths(1);
        return billMonth.atDay(Math.min(closingDay, billMonth.lengthOfMonth()));
    }
}
