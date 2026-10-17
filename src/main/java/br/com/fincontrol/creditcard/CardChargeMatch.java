package br.com.fincontrol.creditcard;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** A manual purchase that may be the same as an imported one. Status: PENDING, or REJECTED (kept apart). */
@Entity
@Table(name = "card_charge_matches")
public class CardChargeMatch {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manual_charge_id", nullable = false) private CreditCardCharge manualCharge;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "imported_charge_id", nullable = false) private CreditCardCharge importedCharge;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected CardChargeMatch() { }

    public CardChargeMatch(CreditCardCharge manualCharge, CreditCardCharge importedCharge) {
        this.id = UUID.randomUUID();
        this.manualCharge = manualCharge;
        this.importedCharge = importedCharge;
        this.status = "PENDING";
        this.createdAt = Instant.now();
    }

    public void reject() { status = "REJECTED"; }
    public UUID getId() { return id; }
    public CreditCardCharge getManualCharge() { return manualCharge; }
    public CreditCardCharge getImportedCharge() { return importedCharge; }
    public String getStatus() { return status; }
}
