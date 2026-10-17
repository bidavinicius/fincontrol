package br.com.fincontrol.creditcard;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Cards and bills are synchronized from Meu Pluggy and exposed read-only. */
@RestController
@RequestMapping("/api")
public class CreditCardController {
    private final CreditCardService service;
    public CreditCardController(CreditCardService service) { this.service = service; }

    @GetMapping("/credit-cards")
    public List<CreditCardResponse> list(@RequestParam String month) { return service.list(parseMonth(month)); }

    private YearMonth parseMonth(String month) {
        try { return YearMonth.parse(month); }
        catch (DateTimeParseException exception) { throw new IllegalArgumentException("Informe o mês no formato AAAA-MM."); }
    }
}
