package br.com.fincontrol.creditcard;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "credit_card_charges")
public class CreditCardCharge {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "credit_card_id", nullable = false) private CreditCard creditCard;
    @Column(nullable = false, length = 180) private String description;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @Column(name = "charged_on", nullable = false) private LocalDate chargedOn;
    @Column(name = "billed_on", nullable = false) private LocalDate billedOn;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(nullable = false, length = 20) private String source = "MANUAL";
    @Column(name = "external_id", length = 150) private String externalId;
    @Column(name = "installment_number") private Integer installmentNumber;
    @Column(name = "total_installments") private Integer totalInstallments;
    @Column(nullable = false) private boolean projected;
    @Column(name = "series_id") private UUID seriesId;
    @Column(nullable = false) private boolean excluded;

    protected CreditCardCharge() { }

    @PrePersist void prePersist() { if (createdAt == null) createdAt = Instant.now(); }

    public static CreditCardCharge imported(CreditCard card, String externalId, String description,
                                            BigDecimal amount, LocalDate chargedOn, LocalDate billedOn) {
        CreditCardCharge charge = new CreditCardCharge();
        charge.id = UUID.randomUUID();
        charge.creditCard = card;
        charge.externalId = externalId;
        charge.source = "PLUGGY";
        charge.updateImported(description, amount, chargedOn, billedOn, null, null, false);
        return charge;
    }

    public void updateImported(String description, BigDecimal amount, LocalDate chargedOn, LocalDate billedOn,
                               Integer installmentNumber, Integer totalInstallments, boolean projected) {
        this.description = description;
        this.amount = amount;
        this.chargedOn = chargedOn;
        this.billedOn = billedOn;
        this.installmentNumber = installmentNumber;
        this.totalInstallments = totalInstallments;
        this.projected = projected;
    }

    public UUID getId() { return id; }
    public CreditCard getCreditCard() { return creditCard; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getChargedOn() { return chargedOn; }
    public LocalDate getBilledOn() { return billedOn; }
    public Instant getCreatedAt() { return createdAt; }
    public String getSource() { return source; }
    public String getExternalId() { return externalId; }
    /** A purchase typed by the user for something the institution did not report; survives synchronizations. */
    public static CreditCardCharge manual(CreditCard card, String description, BigDecimal amount, LocalDate chargedOn,
                                          LocalDate billedOn, Integer number, Integer total, UUID seriesId) {
        CreditCardCharge charge = new CreditCardCharge();
        charge.id = UUID.randomUUID();
        charge.creditCard = card;
        charge.source = "MANUAL";
        charge.seriesId = seriesId;
        charge.updateImported(description, amount, chargedOn, billedOn, number, total, false);
        return charge;
    }

    /** Taken out of the bill by the user; synchronization never resets it. */
    public void setExcluded(boolean excluded) { this.excluded = excluded; }
    public boolean isExcluded() { return excluded; }
    public UUID getSeriesId() { return seriesId; }
    public boolean isManual() { return "MANUAL".equals(source); }
    public Integer getInstallmentNumber() { return installmentNumber; }
    public Integer getTotalInstallments() { return totalInstallments; }
    public boolean isProjected() { return projected; }
    public boolean isImported() { return "PLUGGY".equals(source); }
}
