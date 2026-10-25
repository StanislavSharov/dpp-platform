CREATE TABLE product_categories (
                                    id UUID PRIMARY KEY,
                                    code VARCHAR(50) NOT NULL UNIQUE,
                                    name VARCHAR(100) NOT NULL,
                                    is_active BOOLEAN NOT NULL DEFAULT TRUE,
                                    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE products (
                          id UUID PRIMARY KEY,

                          organization_id UUID NOT NULL
                              REFERENCES organizations(id) ON DELETE CASCADE,

                          category_id UUID NOT NULL
                              REFERENCES product_categories(id) ON DELETE RESTRICT,

                          identifier VARCHAR(100) NOT NULL,
                          name VARCHAR(255) NOT NULL,
                          description TEXT,

                          created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          version BIGINT NOT NULL DEFAULT 0,

                          CONSTRAINT uq_products_organization_identifier
                              UNIQUE (organization_id, identifier)
);

CREATE INDEX idx_products_organization_category
    ON products(organization_id, category_id);

CREATE INDEX idx_products_category_id
    ON products(category_id);