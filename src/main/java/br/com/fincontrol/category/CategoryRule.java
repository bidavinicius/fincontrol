package br.com.fincontrol.category;

import jakarta.persistence.*;
import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "category_rules")
public class CategoryRule {
    @Id private UUID id;
    @Column(nullable = false, length = 180) private String pattern;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20) private CategoryType type;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false) private Category category;

    protected CategoryRule() { }

    public CategoryRule(String pattern, Category category) {
        this.id = UUID.randomUUID();
        update(pattern, category);
    }

    public void update(String pattern, Category category) {
        String normalized = normalize(pattern);
        if (normalized.length() < 2 || normalized.length() > 180) {
            throw new IllegalArgumentException("Informe um estabelecimento ou trecho com 2 a 180 caracteres úteis.");
        }
        this.pattern = normalized;
        this.category = category;
        this.type = category.getType();
    }

    // Match whole words/phrases; ignore accents, letter case and punctuation, not arbitrary substrings.
    public static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    public boolean matches(String description, String transactionType) {
        return type.name().equals(transactionType)
                && (" " + normalize(description) + " ").contains(" " + pattern + " ");
    }

    public UUID getId() { return id; }
    public String getPattern() { return pattern; }
    public CategoryType getType() { return type; }
    public Category getCategory() { return category; }
}
