package br.com.fincontrol.planning;

import br.com.fincontrol.account.AccountType;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class PlanningController {
    private final PlannedEntryService entries;
    private final PlanningService planning;

    public PlanningController(PlannedEntryService entries, PlanningService planning) {
        this.entries = entries;
        this.planning = planning;
    }

    @GetMapping("/planned-entries")
    public List<PlannedEntryResponse> list(@RequestParam String month) { return entries.list(parseMonth(month)); }
    @PostMapping("/planned-entries") @ResponseStatus(HttpStatus.CREATED)
    public PlannedEntryResponse create(@Valid @RequestBody PlannedEntryRequest request) { return entries.create(request); }
    @PutMapping("/planned-entries/{id}")
    public PlannedEntryResponse update(@PathVariable UUID id, @Valid @RequestBody PlannedEntryRequest request) { return entries.update(id, request); }
    @DeleteMapping("/planned-entries/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) { entries.delete(id); }

    @GetMapping("/planning/summary")
    public PlanningSummary summary(@RequestParam String month,
                                   @RequestParam(required = false) AccountType accountType,
                                   @RequestParam(required = false) UUID accountId) {
        return planning.summary(parseMonth(month), accountType, accountId);
    }

    private YearMonth parseMonth(String month) {
        try { return YearMonth.parse(month); }
        catch (DateTimeParseException exception) { throw new IllegalArgumentException("Informe o mês no formato AAAA-MM."); }
    }
}
