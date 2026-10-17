-- Add useful defaults without renaming or replacing existing categories.
INSERT INTO categories (id, name, type, color, created_at)
SELECT gen_random_uuid(), defaults.name, defaults.type, defaults.color, now()
FROM (VALUES
    ('Alimentação', 'EXPENSE', '#C28B63'),
    ('Supermercado', 'EXPENSE', '#819B63'),
    ('Moradia', 'EXPENSE', '#7A8FBA'),
    ('Contas de consumo', 'EXPENSE', '#719CA4'),
    ('Transporte', 'EXPENSE', '#B89460'),
    ('Saúde', 'EXPENSE', '#A9788C'),
    ('Educação', 'EXPENSE', '#8C81B5'),
    ('Lazer', 'EXPENSE', '#B990A6'),
    ('Compras', 'EXPENSE', '#C48E78'),
    ('Assinaturas', 'EXPENSE', '#879BAD'),
    ('Impostos e tarifas', 'EXPENSE', '#A39687'),
    ('Outras despesas', 'EXPENSE', '#8C9992'),
    ('Salário', 'INCOME', '#56866D'),
    ('Trabalho extra', 'INCOME', '#719B84'),
    ('Rendimentos', 'INCOME', '#8A9F64'),
    ('Outras receitas', 'INCOME', '#82968C')
) AS defaults(name, type, color)
WHERE NOT EXISTS (SELECT 1 FROM categories existing
                  WHERE lower(trim(existing.name)) = lower(defaults.name) AND existing.type = defaults.type);

CREATE TABLE category_rules (
    id UUID PRIMARY KEY,
    pattern VARCHAR(180) NOT NULL,
    type VARCHAR(20) NOT NULL,
    category_id UUID NOT NULL REFERENCES categories(id),
    CONSTRAINT uk_category_rules_pattern_type UNIQUE (pattern, type)
);
CREATE INDEX idx_category_rules_category ON category_rules(category_id);
