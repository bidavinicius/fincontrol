package br.com.fincontrol.creditcard;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/card-charge-matches")
public class CardChargeMatchController {
    private final CardChargeMatchService service;
    public CardChargeMatchController(CardChargeMatchService service) { this.service = service; }

    @GetMapping
    public List<CardChargeMatchService.PendingMatch> pending() { return service.pending(); }

    @PostMapping("/{id}/approve") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@PathVariable UUID id) { service.approve(id); }

    @PostMapping("/{id}/reject") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable UUID id) { service.reject(id); }
}
