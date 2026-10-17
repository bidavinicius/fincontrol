package br.com.fincontrol.pluggy;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/integrations/pluggy")
public class PluggyController {
    private final PluggySyncService service;
    public PluggyController(PluggySyncService service) { this.service = service; }
    @GetMapping("/status") public PluggySyncService.Status status() { return service.status(); }
    @PostMapping("/sync") @ResponseStatus(HttpStatus.ACCEPTED)
    public PluggySyncService.Status sync() { return service.start(); }
}
