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
    private static final BigDecimal MIN_PLAUSIBLE_TOTAL = BigDecimal.ONE;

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

    /** Adds a purchase (or a series of installments) that the institution has not reported yet. */
    @Transactional
    public List<CreditCardChargeResponse> createManual(CreditCardChargeRequest request) {
        CreditCard card = cards.findById(request.creditCardId())
                .orElseThrow(() -> new br.com.fincontrol.shared.ResourceNotFoundException("Cartão não encontrado"));
        if (!card.isImported()) throw new IllegalArgumentException("Selecione um cartão sincronizado do Meu Pluggy.");
        YearMonth first;
        try { first = YearMonth.parse(request.firstBillMonth()); }
        catch (java.time.format.DateTimeParseException exception) { throw new IllegalArgumentException("Informe o mês da fatura no formato AAAA-MM."); }
        // Bills close on a similar day every month; reuse the latest real closing day of this card.
        int closingDay = bills.findByCreditCardId(card.getId()).stream().map(CreditCardBill::getClosingDate)
                .max(LocalDate::compareTo).map(LocalDate::getDayOfMonth).orElse(28);
        int total = request.installments();
        UUID series = total > 1 ? UUID.randomUUID() : null;
        List<CreditCardChargeResponse> created = new java.util.ArrayList<>();
        for (int i = 0; i < total; i++) {
            YearMonth month = first.plusMonths(i);
            YearMonth purchaseMonth = YearMonth.from(request.purchaseDate()).plusMonths(i);
            LocalDate billedOn = month.atDay(Math.min(closingDay, month.lengthOfMonth()));
            LocalDate chargedOn = purchaseMonth.atDay(Math.min(request.purchaseDate().getDayOfMonth(), purchaseMonth.lengthOfMonth()));
            created.add(CreditCardChargeResponse.from(charges.save(CreditCardCharge.manual(card,
                    request.description().trim(), request.amount(), chargedOn, billedOn,
                    total > 1 ? i + 1 : null, total > 1 ? total : null, series))));
        }
        return created;
    }

    /** Removes a manual purchase; with series=true, all the installments entered together. */
    @Transactional
    public void deleteManual(UUID id, boolean series) {
        CreditCardCharge charge = charges.findById(id)
                .orElseThrow(() -> new br.com.fincontrol.shared.ResourceNotFoundException("Compra não encontrada"));
        if (!charge.isManual()) throw new IllegalArgumentException("Compras sincronizadas do Meu Pluggy não podem ser excluídas.");
        if (series && charge.getSeriesId() != null) charges.deleteAll(charges.findAllBySeriesId(charge.getSeriesId()));
        else charges.delete(charge);
    }

    private static BigDecimal sum(List<CreditCardCharge> list) {
        return list.stream().map(CreditCardCharge::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Takes a purchase out of the bill (or puts it back); kept across synchronizations. */
    @Transactional
    public CreditCardChargeResponse setExcluded(UUID id, boolean excluded) {
        CreditCardCharge charge = charges.findById(id)
                .orElseThrow(() -> new br.com.fincontrol.shared.ResourceNotFoundException("Compra não encontrada"));
        charge.setExcluded(excluded);
        return CreditCardChargeResponse.from(charge);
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
        LocalDate latestPurchase = charges.latestListedPurchase(card.getId(), today);
        // Institutions report one bill per cycle; the latest closing wins if a month ever returns two.
        List<CreditCardCharge> counted = cardCharges.stream().filter(charge -> !charge.isExcluded()).toList();
        BigDecimal purchases = sum(counted);
        int count = counted.size();
        CreditCardBill bill = cardBills.stream().max(Comparator.comparing(CreditCardBill::getClosingDate)).orElse(null);
        if (bill != null) {
            String status = bill.getClosingDate().isAfter(today) ? "OPEN" : "CLOSED";
            // Some institutions report a near-zero total for a bill that has purchases; trust the purchases then.
            boolean unreliable = bill.getTotalAmount().compareTo(MIN_PLAUSIBLE_TOTAL) < 0 && purchases.signum() > 0;
            // The institution's total plus what the user added by hand, minus what the user took out of the bill.
            BigDecimal manual = sum(counted.stream().filter(CreditCardCharge::isManual).toList());
            BigDecimal removed = sum(cardCharges.stream().filter(c -> c.isExcluded() && !c.isManual()).toList());
            return new CreditCardResponse(card.getId(), card.getName(), card.getInstitution(), card.getCreditLimit(),
                    available, card.getSyncedAt(), unreliable ? purchases : bill.getTotalAmount().add(manual).subtract(removed), unreliable, status,
                    bill.getClosingDate(), bill.isClosingEstimated(), bill.getDueDate(), count, details,
                    card.getSourceUpdatedAt(), latestPurchase);
        }
        LocalDate closing = cardCharges.stream().map(CreditCardCharge::getBilledOn).max(LocalDate::compareTo).orElse(null);
        return new CreditCardResponse(card.getId(), card.getName(), card.getInstitution(), card.getCreditLimit(),
                available, card.getSyncedAt(), purchases, true, "PENDING", closing, true, null, count, details,
                card.getSourceUpdatedAt(), latestPurchase);
    }
}
