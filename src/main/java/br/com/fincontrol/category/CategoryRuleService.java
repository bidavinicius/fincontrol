package br.com.fincontrol.category;

import br.com.fincontrol.shared.ResourceNotFoundException;
import br.com.fincontrol.transaction.FinancialTransactionRepository;
import br.com.fincontrol.transaction.TransactionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class CategoryRuleService {
    private final CategoryRuleRepository rules;
    private final CategoryRepository categories;
    private final FinancialTransactionRepository transactions;

    public CategoryRuleService(CategoryRuleRepository rules, CategoryRepository categories,
                               FinancialTransactionRepository transactions) {
        this.rules = rules;
        this.categories = categories;
        this.transactions = transactions;
    }

    public record Request(@NotBlank @Size(max = 180) String pattern, @NotNull UUID categoryId) { }
    public record Response(UUID id, String pattern, UUID categoryId, CategoryType type) {
        static Response from(CategoryRule rule) {
            return new Response(rule.getId(), rule.getPattern(), rule.getCategory().getId(), rule.getType());
        }
    }
    public record Applied(int categorized) { }

    @Transactional(readOnly = true)
    public List<Response> list() { return rulesForMatching().stream().map(Response::from).toList(); }

    @Transactional(readOnly = true)
    public List<CategoryRule> rulesForMatching() {
        // More specific phrases win; tie order is stable between synchronizations.
        return rules.findAll().stream().sorted(Comparator
                .comparingInt((CategoryRule rule) -> rule.getPattern().length()).reversed()
                .thenComparing(CategoryRule::getPattern).thenComparing(CategoryRule::getId)).toList();
    }

    public static Category match(List<CategoryRule> orderedRules, String description, TransactionType type) {
        return orderedRules.stream().filter(rule -> rule.matches(description, type.name()))
                .map(CategoryRule::getCategory).findFirst().orElse(null);
    }

    @Transactional(readOnly = true)
    public Category match(String description, TransactionType type) {
        return match(rulesForMatching(), description, type);
    }

    @Transactional
    public Response save(UUID id, Request request) {
        Category category = categories.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));
        CategoryRule rule = id == null ? new CategoryRule(request.pattern(), category) : find(id);
        rule.update(request.pattern(), category);
        return Response.from(rules.save(rule));
    }

    @Transactional
    public void delete(UUID id) { rules.delete(find(id)); }

    @Transactional
    public Applied applyToUncategorized() {
        List<CategoryRule> orderedRules = rulesForMatching();
        int count = 0;
        for (var transaction : transactions.findByCategoryIsNull()) {
            Category category = match(orderedRules, transaction.getDescription(), transaction.getType());
            if (category != null) {
                transaction.categorize(category);
                count++;
            }
        }
        return new Applied(count);
    }

    private CategoryRule find(UUID id) {
        return rules.findById(id).orElseThrow(() -> new ResourceNotFoundException("Regra não encontrada"));
    }
}
