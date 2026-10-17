package br.com.fincontrol.creditcard;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Read-only view of the cards and bills synchronized from Meu Pluggy. */
@Service
public class CreditCardService {
    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    private final CreditCardRepository cards;
    private final CreditCardChargeRepository charges;
    private final CreditCardBillRepository bills;
    private final Clock clock;

    @Autowired
    public CreditCardService(CreditCardRepository cards, CreditCardChargeRepository charges,
                             CreditCardBillRepository bills) {
        this(cards, charges, bills, Clock.system(ZONE));
    }

    CreditCardService(CreditCardRepository cards, CreditCardChargeRepository charges,
                      CreditCardBillRepository bills, Clock clock) {
        this.cards = cards;
        this.charges = charges;
        this.bills = bills;
        this.clock = clock;
    }

    /** Each card's bill that closes in the given month. */
    @Transactional(readOnly = true)
    public List<CreditCardResponse> list(YearMonth month) {
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        Map<UUID, List<CreditCardCharge>> chargesByCard = charges.findAllByBilledOnBetweenOrderByChargedOnDesc(start, end)
                .stream().collect(Collectors.groupingBy(charge -> charge.getCreditCard().getId()));
        Map<UUID, List<CreditCardBill>> billsByCard = bills.findAllByClosingDateBetween(start, end)
                .stream().collect(Collectors.groupingBy(bill -> bill.getCreditCard().getId()));
        LocalDate today = LocalDate.now(clock);
        return cards.findAllBySource("PLUGGY").stream()
                .sorted(Comparator.comparing(CreditCard::getName, String.CASE_INSENSITIVE_ORDER))
                .map(card -> response(card, billsByCard.getOrDefault(card.getId(), List.of()),
                        chargesByCard.getOrDefault(card.getId(), List.of()), today))
                .toList();
    }

    private CreditCardResponse response(CreditCard card, List<CreditCardBill> cardBills,
                                        List<CreditCardCharge> cardCharges, LocalDate today) {
        List<CreditCardChargeResponse> details = cardCharges.stream().map(CreditCardChargeResponse::from).toList();
        BigDecimal available = card.getAvailableCreditLimit();
        // Institutions report one bill per cycle; the latest closing wins if a month ever returns two.
        CreditCardBill bill = cardBills.stream().max(Comparator.comparing(CreditCardBill::getClosingDate)).orElse(null);
        if (bill != null) {
            String status = bill.getClosingDate().isAfter(today) ? "OPEN" : "CLOSED";
            return new CreditCardResponse(card.getId(), card.getName(), card.getInstitution(), card.getCreditLimit(),
                    available, card.getSyncedAt(), bill.getTotalAmount(), status, bill.getClosingDate(),
                    bill.isClosingEstimated(), bill.getDueDate(), details.size(), details);
        }
        BigDecimal pending = cardCharges.stream().map(CreditCardCharge::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDate closing = cardCharges.stream().map(CreditCardCharge::getBilledOn).max(LocalDate::compareTo).orElse(null);
        return new CreditCardResponse(card.getId(), card.getName(), card.getInstitution(), card.getCreditLimit(),
                available, card.getSyncedAt(), pending, "PENDING", closing, true, null, details.size(), details);
    }
}
