package br.com.fincontrol.transaction;

import br.com.fincontrol.account.Account;
import br.com.fincontrol.category.Category;
import br.com.fincontrol.creditcard.CreditCard;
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
import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class FinancialTransaction {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, length = 180)
    private String description;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    @Column(name = "charged_on")
    private LocalDate chargedOn;

    @Column(nullable = false)
    private boolean scheduled;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionRecurrence recurrence;

    @Column(name = "recurrence_end_on")
    private LocalDate recurrenceEndOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "credit_card_id")
    private CreditCard creditCard;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionSource source;

    @Column(name = "external_id", length = 150)
    private String externalId;

    @Column(name = "type_manually_adjusted", nullable = false)
    private boolean typeManuallyAdjusted;

    @Column(name = "payment_method_manually_adjusted", nullable = false)
    private boolean paymentMethodManuallyAdjusted;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "matched_scheduled_transaction_id")
    private FinancialTransaction matchedScheduledTransaction;

    @Column(name = "auto_match_description", length = 180)
    private String autoMatchDescription;

    @Column(name = "auto_match_amount", precision = 19, scale = 2)
    private BigDecimal autoMatchAmount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FinancialTransaction() {
    }

    public FinancialTransaction(Account account, Category category, String description, BigDecimal amount,
                                TransactionType type, LocalDate occurredOn, TransactionSource source,
                                String externalId) {
        if (amount.signum() <= 0) throw new IllegalArgumentException("Amount must be greater than zero");
        this.id = UUID.randomUUID();
        this.account = account;
        this.category = category;
        this.description = description;
        this.amount = amount;
        this.type = type;
        this.occurredOn = occurredOn;
        this.source = source;
        this.externalId = externalId;
        this.scheduled = false;
        this.recurrence = TransactionRecurrence.NONE;
        this.paymentMethod = type == TransactionType.EXPENSE ? PaymentMethod.DEBIT : PaymentMethod.NONE;
    }

    @PrePersist
    void prePersist() {
        if (id == null) id = UUID.randomUUID();
        if (createdAt == null) createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Account getAccount() { return account; }
    public Category getCategory() { return category; }
    public String getDescription() { return description; }
    public BigDecimal getAmount() { return amount; }
    public TransactionType getType() { return type; }
    public LocalDate getOccurredOn() { return occurredOn; }
    public LocalDate getChargedOn() { return chargedOn; }
    public boolean isScheduled() { return scheduled; }
    public TransactionRecurrence getRecurrence() { return recurrence; }
    public LocalDate getRecurrenceEndOn() { return recurrenceEndOn; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public CreditCard getCreditCard() { return creditCard; }
    public TransactionSource getSource() { return source; }
    public String getExternalId() { return externalId; }
    public boolean isTypeManuallyAdjusted() { return typeManuallyAdjusted; }
    public boolean isPaymentMethodManuallyAdjusted() { return paymentMethodManuallyAdjusted; }
    public FinancialTransaction getMatchedScheduledTransaction() { return matchedScheduledTransaction; }
    public String getAutoMatchDescription() { return autoMatchDescription; }
    public BigDecimal getAutoMatchAmount() { return autoMatchAmount; }
    public Instant getCreatedAt() { return createdAt; }

    public void categorize(Category category) {
        if (category != null && !category.getType().name().equals(type.name())) {
            throw new IllegalArgumentException("Categoria incompatível com o tipo do lançamento");
        }
        this.category = category;
    }

    public void update(Account account, Category category, String description, BigDecimal amount,
                       TransactionType type, LocalDate occurredOn) {
        if (amount.signum() <= 0) throw new IllegalArgumentException("Amount must be greater than zero");
        this.account = account;
        this.category = category;
        this.description = description;
        this.amount = amount;
        this.type = type;
        this.occurredOn = occurredOn;
    }

    public void assignBillingDate(LocalDate purchaseDate, LocalDate billingDate) {
        this.chargedOn = purchaseDate;
        this.occurredOn = billingDate;
    }

    public void clearBillingDate() {
        this.chargedOn = null;
    }

    public void adjustImportedClassification(TransactionType type, Category category,
                                             PaymentMethod paymentMethod,
                                             FinancialTransaction scheduledTransaction) {
        if (source != TransactionSource.PLUGGY) {
            throw new IllegalArgumentException("Ajuste de classificação disponível apenas para lançamentos importados");
        }
        if (category != null && !category.getType().name().equals(type.name())) {
            throw new IllegalArgumentException("Categoria incompatível com o tipo do lançamento");
        }
        this.type = type;
        this.category = category;
        PaymentMethod normalizedPayment = type == TransactionType.EXPENSE
                ? (paymentMethod == null ? PaymentMethod.DEBIT : paymentMethod) : PaymentMethod.NONE;
        if (type == TransactionType.EXPENSE && normalizedPayment == PaymentMethod.NONE) {
            throw new IllegalArgumentException("Informe se a despesa é no crédito ou débito");
        }
        if (scheduledTransaction != null && (type != TransactionType.EXPENSE
                || normalizedPayment != PaymentMethod.CREDIT)) {
            throw new IllegalArgumentException("Somente uma despesa no crédito pode ser assimilada");
        }
        if (matchedScheduledTransaction != null && matchedScheduledTransaction != scheduledTransaction) {
            matchedScheduledTransaction.clearAutomaticMatch();
        }
        this.paymentMethod = normalizedPayment;
        this.creditCard = null;
        this.matchedScheduledTransaction = scheduledTransaction;
        if (scheduledTransaction != null) {
            scheduledTransaction.configureAutomaticMatch(description, amount);
        }
        this.typeManuallyAdjusted = true;
        this.paymentMethodManuallyAdjusted = true;
    }

    public void refreshImported(Account account, Category category, String description, BigDecimal amount,
                                TransactionType providerType, LocalDate occurredOn) {
        TransactionType effectiveType = typeManuallyAdjusted ? type : providerType;
        update(account, category, description, amount, effectiveType, occurredOn);
        if (effectiveType == TransactionType.INCOME) {
            this.paymentMethod = PaymentMethod.NONE;
            this.matchedScheduledTransaction = null;
        } else if (!paymentMethodManuallyAdjusted && matchedScheduledTransaction == null) {
            this.paymentMethod = PaymentMethod.DEBIT;
        }
    }

    public void applyAutomaticMatch(FinancialTransaction scheduledTransaction) {
        if (source != TransactionSource.PLUGGY || type != TransactionType.EXPENSE
                || paymentMethodManuallyAdjusted || scheduledTransaction == null) return;
        this.paymentMethod = PaymentMethod.CREDIT;
        this.matchedScheduledTransaction = scheduledTransaction;
    }

    public void configureAutomaticMatch(String description, BigDecimal amount) {
        if (!scheduled || type != TransactionType.EXPENSE) {
            throw new IllegalArgumentException("Selecione uma despesa programada válida");
        }
        this.autoMatchDescription = normalizeMatchDescription(description);
        this.autoMatchAmount = amount;
    }

    public void clearAutomaticMatch() {
        this.autoMatchDescription = null;
        this.autoMatchAmount = null;
    }

    public static String normalizeMatchDescription(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", " ").trim().replaceAll("\\s+", " ");
        return normalized.length() > 180 ? normalized.substring(0, 180) : normalized;
    }

    public void configurePlanning(boolean scheduled, TransactionRecurrence recurrence,
                                  LocalDate recurrenceEndOn, PaymentMethod paymentMethod,
                                  CreditCard creditCard) {
        TransactionRecurrence normalizedRecurrence = recurrence == null ? TransactionRecurrence.NONE : recurrence;
        PaymentMethod normalizedPayment = paymentMethod == null
                ? (type == TransactionType.EXPENSE ? PaymentMethod.DEBIT : PaymentMethod.NONE)
                : paymentMethod;
        if (!scheduled && normalizedRecurrence != TransactionRecurrence.NONE) {
            throw new IllegalArgumentException("Somente lançamentos programados podem ter recorrência");
        }
        if (normalizedRecurrence != TransactionRecurrence.NONE && recurrenceEndOn == null) {
            throw new IllegalArgumentException("Informe quando a recorrência termina");
        }
        LocalDate firstOccurrence = chargedOn == null ? occurredOn : chargedOn;
        if (recurrenceEndOn != null && recurrenceEndOn.isBefore(firstOccurrence)) {
            throw new IllegalArgumentException("O fim da recorrência não pode ser anterior à primeira ocorrência");
        }
        if (type == TransactionType.INCOME && normalizedPayment != PaymentMethod.NONE) {
            throw new IllegalArgumentException("Forma de pagamento é aplicável somente a despesas");
        }
        if (type == TransactionType.EXPENSE && normalizedPayment == PaymentMethod.NONE) {
            throw new IllegalArgumentException("Informe se a despesa é no crédito ou débito");
        }
        if (creditCard != null && normalizedPayment != PaymentMethod.CREDIT) {
            throw new IllegalArgumentException("Um cartão só pode ser vinculado a uma despesa no crédito");
        }
        this.scheduled = scheduled;
        this.recurrence = normalizedRecurrence;
        this.recurrenceEndOn = normalizedRecurrence == TransactionRecurrence.NONE ? null : recurrenceEndOn;
        this.paymentMethod = normalizedPayment;
        this.creditCard = creditCard;
    }
}
