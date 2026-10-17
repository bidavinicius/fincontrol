package br.com.fincontrol.category;

import br.com.fincontrol.transaction.FinancialTransactionRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CategoryServiceTest {

    private final CategoryRepository categoryRepository = mock(CategoryRepository.class);
    private final FinancialTransactionRepository transactionRepository = mock(FinancialTransactionRepository.class);
    private final CategoryRuleRepository rules = mock(CategoryRuleRepository.class);
    private final CategoryService service = new CategoryService(categoryRepository, transactionRepository, rules);

    @Test
    void shouldProtectCategoriesUsedByRules() {
        Category category = new Category("Mercado", CategoryType.EXPENSE, "#111111");
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        when(rules.existsByCategoryId(category.getId())).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.delete(category.getId()));
        assertThrows(IllegalArgumentException.class, () -> service.update(category.getId(),
                new CategoryRequest("Mercado", CategoryType.INCOME, "#111111")));
    }

    @Test
    void shouldUpdateCategory() {
        UUID id = UUID.randomUUID();
        Category category = new Category("Mercado", CategoryType.EXPENSE, "#111111");
        when(categoryRepository.findById(id)).thenReturn(Optional.of(category));

        CategoryResponse response = service.update(id, new CategoryRequest("Lazer", CategoryType.EXPENSE, "#222222"));

        assertEquals("Lazer", response.name());
        assertEquals("#222222", response.color());
    }

    @Test
    void shouldRejectDeletingCategoryWithTransactions() {
        UUID id = UUID.randomUUID();
        Category category = new Category("Mercado", CategoryType.EXPENSE, "#111111");
        when(categoryRepository.findById(id)).thenReturn(Optional.of(category));
        when(transactionRepository.existsByCategoryId(id)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.delete(id));
    }

    @Test
    void shouldRejectChangingTypeOfUsedCategory() {
        Category category = new Category("Mercado", CategoryType.EXPENSE, "#111111");
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        when(transactionRepository.existsByCategoryId(category.getId())).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.update(category.getId(),
                new CategoryRequest("Mercado", CategoryType.INCOME, "#111111")));
        assertEquals(CategoryType.EXPENSE, category.getType());
    }

    @Test
    void shouldAllowChangingTypeOfUnusedCategory() {
        Category category = new Category("Outros", CategoryType.EXPENSE, "#111111");
        when(categoryRepository.findById(category.getId())).thenReturn(Optional.of(category));
        assertEquals(CategoryType.INCOME, service.update(category.getId(),
                new CategoryRequest("Outros", CategoryType.INCOME, "#111111")).type());
    }
}
