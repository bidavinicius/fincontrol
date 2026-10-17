package br.com.fincontrol.planning;

import br.com.fincontrol.creditcard.CreditCard;
import br.com.fincontrol.creditcard.CreditCardRepository;
import br.com.fincontrol.shared.ResourceNotFoundException;
import br.com.fincontrol.transaction.TransactionType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@Service
public class PlannedEntryService {
    private final PlannedEntryRepository entries;
    private final CreditCardRepository cards;

    public PlannedEntryService(PlannedEntryRepository entries, CreditCardRepository cards) {
        this.entries = entries;
        this.cards = cards;
    }

    @Transactional(readOnly = true)
    public List<PlannedEntryResponse> list(YearMonth month) {
        return entries.findAllByScheduledOnBetweenOrderByScheduledOnAsc(month.atDay(1), month.atEndOfMonth())
                .stream().map(PlannedEntryResponse::from).toList();
    }

    @Transactional
    public PlannedEntryResponse create(PlannedEntryRequest request) {
        return PlannedEntryResponse.from(entries.save(new PlannedEntry(resolveCard(request), request)));
    }

    @Transactional
    public PlannedEntryResponse update(UUID id, PlannedEntryRequest request) {
        PlannedEntry entry = entries.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lançamento programado não encontrado"));
        entry.update(resolveCard(request), request);
        return PlannedEntryResponse.from(entry);
    }

    @Transactional
    public void delete(UUID id) {
        PlannedEntry entry = entries.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lançamento programado não encontrado"));
        entries.delete(entry);
    }

    private CreditCard resolveCard(PlannedEntryRequest request) {
        if (request.type() == TransactionType.INCOME && (request.creditCardId() != null || request.deductFromCardBill())) {
            throw new IllegalArgumentException("Uma entrada programada não pode ser vinculada a cartão.");
        }
        if (request.deductFromCardBill() && request.creditCardId() == null) {
            throw new IllegalArgumentException("Selecione o cartão cuja fatura deve receber o abatimento.");
        }
        return request.creditCardId() == null ? null : cards.findById(request.creditCardId())
                .orElseThrow(() -> new ResourceNotFoundException("Cartão não encontrado"));
    }
}
