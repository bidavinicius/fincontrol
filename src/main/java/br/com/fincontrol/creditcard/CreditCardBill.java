package br.com.fincontrol.creditcard;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "credit_card_bills")
public class CreditCardBill {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "credit_card_id", nullable = false) private CreditCard creditCard;
    @Column(name = "external_id", nullable = false, unique = true, length = 150) private String externalId;
    @Column(name = "due_date", nullable = false) private LocalDate dueDate;
    @Column(name = "closing_date") private LocalDate closingDate;
    @Column(name = "closing_date_estimated", nullable = false) private boolean closingEstimated;
    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2) private BigDecimal totalAmount;
    @Column(name = "synced_at", nullable = false) private Instant syncedAt;

    protected CreditCardBill() { }

    public CreditCardBill(CreditCard card, String externalId) {
        this.id = UUID.randomUUID();
        this.creditCard = card;
        this.externalId = externalId;
    }

    public void update(CreditCard card, LocalDate dueDate, LocalDate closingDate, boolean closingEstimated,
                       BigDecimal totalAmount) {
        this.creditCard = card;
        this.dueDate = dueDate;
        this.closingDate = closingDate;
        this.closingEstimated = closingEstimated;
        this.totalAmount = totalAmount;
        this.syncedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public CreditCard getCreditCard() { return creditCard; }
    public String getExternalId() { return externalId; }
    public LocalDate getDueDate() { return dueDate; }
    public LocalDate getClosingDate() { return closingDate; }
    public boolean isClosingEstimated() { return closingEstimated; }
    public BigDecimal getTotalAmount() { return totalAmount; }
}
