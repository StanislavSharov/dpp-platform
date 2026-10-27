CREATE TABLE passports (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES products(id),
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uq_passports_product UNIQUE (product_id),
    CONSTRAINT ck_passports_status CHECK (status IN ('DRAFT', 'VALIDATED', 'PUBLISHED'))
);
