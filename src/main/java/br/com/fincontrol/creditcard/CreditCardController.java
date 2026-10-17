package br.com.fincontrol.creditcard;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

/** Cards and bills come from Meu Pluggy; only purchases the institution did not report can be added by hand. */
@RestController
@RequestMapping("/api")
public class CreditCardController {
    private final CreditCardService service;
    public CreditCardController(CreditCardService service) { this.service = service; }

    @GetMapping("/credit-cards")
    public List<CreditCardResponse> list(@RequestParam String month) { return service.list(parseMonth(month)); }

    @PostMapping("/card-charges") @ResponseStatus(HttpStatus.CREATED)
    public List<CreditCardChargeResponse> createCharge(@Valid @RequestBody CreditCardChargeRequest request) {
        return service.createManual(request);
    }

    @PatchMapping("/card-charges/{id}/excluded")
    public CreditCardChargeResponse setExcluded(@PathVariable UUID id, @RequestParam boolean value) {
        return service.setExcluded(id, value);
    }

    @DeleteMapping("/card-charges/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCharge(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean series) {
        service.deleteManual(id, series);
    }

    private YearMonth parseMonth(String month) {
        try { return YearMonth.parse(month); }
        catch (DateTimeParseException exception) { throw new IllegalArgumentException("Informe o mês no formato AAAA-MM."); }
    }
}
