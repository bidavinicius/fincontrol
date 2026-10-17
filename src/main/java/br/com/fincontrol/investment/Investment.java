package br.com.fincontrol.investment;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "investments")
public class Investment {
    @Id private UUID id;
    @Column(nullable = false, length = 180) private String name;
    @Column(length = 80) private String code;
    @Column(nullable = false, length = 100) private String institution;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private InvestmentType type;
    @Column(precision = 24, scale = 8) private BigDecimal quantity;
    @Column(name = "invested_amount", precision = 19, scale = 2) private BigDecimal investedAmount;
    @Column(name = "current_value", nullable = false, precision = 19, scale = 2) private BigDecimal currentValue;
    @Column(name = "reference_date", nullable = false) private LocalDate referenceDate;
    @Column(nullable = false, length = 20) private String source;
    @Column(name = "external_id", length = 150) private String externalId;
    @Column(name = "item_id", length = 150) private String itemId;
    @Column(name = "synced_at") private Instant syncedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected Investment() { }

    public Investment(InvestmentRequest request) {
        id = UUID.randomUUID();
        source = "MANUAL";
        createdAt = Instant.now();
        update(request);
    }

    public void update(InvestmentRequest request) {
        name = request.name().trim();
        code = request.code() == null ? null : request.code().trim();
        institution = request.institution().trim();
        type = request.type();
        quantity = request.quantity();
        investedAmount = request.investedAmount();
        currentValue = request.currentValue();
        referenceDate = request.referenceDate();
    }

    public void markImported(String externalId, String itemId) {
        this.externalId = externalId;
        this.itemId = itemId;
        this.source = "PLUGGY";
        this.syncedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getCode() { return code; }
    public String getInstitution() { return institution; }
    public InvestmentType getType() { return type; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getInvestedAmount() { return investedAmount; }
    public BigDecimal getCurrentValue() { return currentValue; }
    public LocalDate getReferenceDate() { return referenceDate; }
    public String getSource() { return source; }
    public String getExternalId() { return externalId; }
    public Instant getSyncedAt() { return syncedAt; }
}
