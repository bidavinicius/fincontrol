package br.com.fincontrol.category;

import br.com.fincontrol.shared.ResourceNotFoundException;
import br.com.fincontrol.transaction.FinancialTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository repository;
    private final FinancialTransactionRepository transactionRepository;

    public CategoryService(CategoryRepository repository, FinancialTransactionRepository transactionRepository) {
        this.repository = repository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        Category category = new Category(request.name().trim(), request.type(), request.color());
        return CategoryResponse.from(repository.save(category));
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return repository.findAll().stream().map(CategoryResponse::from).toList();
    }

    @Transactional
    public CategoryResponse update(UUID id, CategoryRequest request) {
        Category category = findById(id);
        category.update(request.name().trim(), request.type(), request.color());
        return CategoryResponse.from(category);
    }

    @Transactional
    public void delete(UUID id) {
        Category category = findById(id);
        if (transactionRepository.existsByCategoryId(id)) {
            throw new IllegalArgumentException("Não é possível excluir uma categoria que possui transações");
        }
        repository.delete(category);
    }

    private Category findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada"));
    }
}
