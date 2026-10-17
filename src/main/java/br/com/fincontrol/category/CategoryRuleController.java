package br.com.fincontrol.category;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/category-rules")
public class CategoryRuleController {
    private final CategoryRuleService service;
    public CategoryRuleController(CategoryRuleService service) { this.service = service; }

    @GetMapping
    public List<CategoryRuleService.Response> list() { return service.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryRuleService.Response create(@Valid @RequestBody CategoryRuleService.Request request) {
        return service.save(null, request);
    }

    @PutMapping("/{id}")
    public CategoryRuleService.Response update(@PathVariable UUID id, @Valid @RequestBody CategoryRuleService.Request request) {
        return service.save(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) { service.delete(id); }

    @PostMapping("/apply")
    public CategoryRuleService.Applied apply() { return service.applyToUncategorized(); }
}
