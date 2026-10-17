package br.com.fincontrol.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "custom_name", length = 100)
    private String customName;

    @Column(nullable = false, length = 100)
    private String institution;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccountType type;

    @Column(name = "current_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal currentBalance;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false, length = 20)
    private String source = "MANUAL";
    @Column(name = "external_id", length = 150)
    private String externalId;
    @Column(name = "synced_at")
    private Instant syncedAt;

    protected Account() {
    }

    public Account(String name, String institution, AccountType type, BigDecimal currentBalance) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.institution = institution;
        this.type = type;
        this.currentBalance = currentBalance;
        this.currency = "BRL";
        this.active = true;
    }

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getName() { return customName == null ? name : customName; }
    public String getInstitution() { return institution; }
    public AccountType getType() { return type; }
    public BigDecimal getCurrentBalance() { return currentBalance; }
    public String getCurrency() { return currency; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public String getSource() { return source; }
    public Instant getSyncedAt() { return syncedAt; }
    public boolean isImported() { return "PLUGGY".equals(source); }

    public void markImported(String externalId) {
        this.source = "PLUGGY";
        this.externalId = externalId;
        this.syncedAt = Instant.now();
    }

    public void update(String name, String institution, AccountType type, BigDecimal currentBalance) {
        this.name = name;
        this.institution = institution;
        this.type = type;
        this.currentBalance = currentBalance;
    }

    public void rename(String customName) {
        this.customName = customName;
    }
}
