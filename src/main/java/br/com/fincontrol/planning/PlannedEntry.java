package br.com.fincontrol.planning;

import br.com.fincontrol.creditcard.CreditCard;
import br.com.fincontrol.transaction.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "planned_entries")
public class PlannedEntry {
    @Id private UUID id;
    @Column(nullable = false, length = 180) private String description;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private TransactionType type;
    @Column(name = "scheduled_on", nullable = false) private LocalDate scheduledOn;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "credit_card_id") private CreditCard creditCard;
    @Column(name = "deduct_from_card_bill", nullable = false) private boolean deductFromCardBill;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected PlannedEntry() { }

    public PlannedEntry(CreditCard creditCard, PlannedEntryRequest request) {
        id = UUID.randomUUID();
        update(creditCard, request);
    }

    @PrePersist void prePersist() { if (createdAt == null) createdAt = Instant.now(); }

    public void update(CreditCard creditCard, PlannedEntryRequest request) {
        description = request.description().trim();
        amount = request.amount();
        type = request.type();
        scheduledOn = request.scheduledOn();
        this.creditCard = creditCard;
        deductFromCardBill = request.deductFromCardBill();
    }

    public UUID getId() { return id; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public TransactionType getType() { return type; }
    public LocalDate getScheduledOn() { return scheduledOn; }
    public CreditCard getCreditCard() { return creditCard; }
    public boolean isDeductFromCardBill() { return deductFromCardBill; }
}
