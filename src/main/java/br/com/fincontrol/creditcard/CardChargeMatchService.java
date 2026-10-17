package br.com.fincontrol.creditcard;

import br.com.fincontrol.shared.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * After each synchronization, manual purchases are compared with the imported ones of the same card: same amount
 * and a purchase date at most one day apart (institutions may record the next day). Each candidate pair becomes a
 * pending item; approving drops the manual purchase, rejecting keeps both and the pair is never proposed again.
 */
@Service
public class CardChargeMatchService {
    public record ChargeView(UUID id, String description, BigDecimal amount, java.time.LocalDate chargedOn,
                             java.time.LocalDate billedOn, Integer installmentNumber, Integer totalInstallments) {
        static ChargeView of(CreditCardCharge charge) {
            return new ChargeView(charge.getId(), charge.getDescription(), charge.getAmount(), charge.getChargedOn(),
                    charge.getBilledOn(), charge.getInstallmentNumber(), charge.getTotalInstallments());
        }
    }
    public record PendingMatch(UUID id, UUID creditCardId, String creditCardName, ChargeView manual, ChargeView imported) { }

    private final CardChargeMatchRepository matches;
    private final CreditCardChargeRepository charges;
    private final CreditCardRepository cards;

    public CardChargeMatchService(CardChargeMatchRepository matches, CreditCardChargeRepository charges,
                                  CreditCardRepository cards) {
        this.matches = matches;
        this.charges = charges;
        this.cards = cards;
    }

    /** Returns how many new pending pairs were created. */
    @Transactional
    public int proposeMatches() {
        int created = 0;
        for (CreditCard card : cards.findAllBySource("PLUGGY")) {
            List<CreditCardCharge> imported = charges.findByCreditCardIdAndSource(card.getId(), "PLUGGY").stream()
                    .filter(charge -> !charge.isProjected()).toList();
            for (CreditCardCharge manual : charges.findByCreditCardIdAndSource(card.getId(), "MANUAL")) {
                for (CreditCardCharge candidate : imported) {
                    if (sameCharge(manual, candidate)
                            && !matches.existsByManualChargeIdAndImportedChargeId(manual.getId(), candidate.getId())) {
                        matches.save(new CardChargeMatch(manual, candidate));
                        created++;
                    }
                }
            }
        }
        return created;
    }

    static boolean sameCharge(CreditCardCharge manual, CreditCardCharge imported) {
        return manual.getAmount().compareTo(imported.getAmount()) == 0
                && Math.abs(ChronoUnit.DAYS.between(manual.getChargedOn(), imported.getChargedOn())) <= 1;
    }

    @Transactional(readOnly = true)
    public List<PendingMatch> pending() {
        return matches.findAllByStatusOrderByCreatedAtAsc("PENDING").stream()
                .map(match -> new PendingMatch(match.getId(), match.getManualCharge().getCreditCard().getId(),
                        match.getManualCharge().getCreditCard().getName(),
                        ChargeView.of(match.getManualCharge()), ChargeView.of(match.getImportedCharge())))
                .toList();
    }

    /** Same purchase: the manual one is no longer needed (its other pending pairs go with it). */
    @Transactional
    public void approve(UUID id) {
        CardChargeMatch match = find(id);
        CreditCardCharge manual = match.getManualCharge();
        matches.delete(match);
        matches.flush();
        charges.delete(manual);
    }

    /** Different purchases: keep both. */
    @Transactional
    public void reject(UUID id) {
        find(id).reject();
    }

    private CardChargeMatch find(UUID id) {
        CardChargeMatch match = matches.findById(id).orElseThrow(() -> new ResourceNotFoundException("Pendência não encontrada"));
        if (!"PENDING".equals(match.getStatus())) throw new IllegalArgumentException("Esta pendência já foi resolvida.");
        return match;
    }
}
