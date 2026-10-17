package br.com.fincontrol.category;

import br.com.fincontrol.account.*;
import br.com.fincontrol.transaction.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CategoryRuleServiceTest {
    private final CategoryRuleRepository rules = mock(CategoryRuleRepository.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
    private final CategoryRuleService service = new CategoryRuleService(rules, categories, transactions);
    private final Category food = new Category("Alimentação", CategoryType.EXPENSE, "#123456");

    @Test void shouldNormalizeAndMatchWholePhrasesOnly() {
        CategoryRule rule = new CategoryRule("CAFÉ CENTRAL", food);
        assertTrue(rule.matches("Compra - Cafe Central * 004", "EXPENSE"));
        assertFalse(rule.matches("Cafe Centralizado", "EXPENSE"));
        assertFalse(rule.matches("Cafe Central", "INCOME"));
        assertThrows(IllegalArgumentException.class, () -> new CategoryRule("***", food));
    }

    @Test void shouldPreferMoreSpecificRules() {
        Category groceries = new Category("Supermercado", CategoryType.EXPENSE, "#123456");
        when(rules.findAll()).thenReturn(List.of(new CategoryRule("mercado", food), new CategoryRule("mercado central", groceries)));
        assertEquals(groceries, service.match("Compra MERCADO CENTRAL 123", TransactionType.EXPENSE));
        assertNull(service.match("Compra desconhecida", TransactionType.EXPENSE));
    }

    @Test void shouldApplyOnlyMatchingUncategorizedTransactions() {
        Account account = new Account("Conta", "Banco", AccountType.CHECKING, BigDecimal.TEN);
        FinancialTransaction match = transaction(account, "Padaria", TransactionType.EXPENSE);
        FinancialTransaction unknown = transaction(account, "Desconhecido", TransactionType.EXPENSE);
        FinancialTransaction income = transaction(account, "Padaria", TransactionType.INCOME);
        when(rules.findAll()).thenReturn(List.of(new CategoryRule("padaria", food)));
        when(transactions.findByCategoryIsNull()).thenReturn(List.of(match, unknown, income));
        assertEquals(1, service.applyToUncategorized().categorized());
        assertEquals(food, match.getCategory());
        assertNull(unknown.getCategory());
        assertNull(income.getCategory());
        verify(transactions, never()).findAll();
    }

    @Test void shouldUpdateAndDeleteRuleWithoutEditingTransactions() {
        CategoryRule rule = new CategoryRule("antiga", food);
        when(rules.findById(rule.getId())).thenReturn(Optional.of(rule));
        when(categories.findById(food.getId())).thenReturn(Optional.of(food));
        when(rules.save(rule)).thenReturn(rule);
        assertEquals("nova padaria", service.save(rule.getId(), new CategoryRuleService.Request("Nova Padaria", food.getId())).pattern());
        service.delete(rule.getId());
        verify(rules).delete(rule);
        verifyNoInteractions(transactions);
    }

    private FinancialTransaction transaction(Account account, String description, TransactionType type) {
        return new FinancialTransaction(account, null, description, BigDecimal.ONE, type, LocalDate.now(), TransactionSource.MANUAL, null);
    }
}
