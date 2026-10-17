package br.com.fincontrol.category;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface CategoryRuleRepository extends JpaRepository<CategoryRule, UUID> {
    boolean existsByCategoryId(UUID categoryId);
}
