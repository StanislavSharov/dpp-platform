CREATE TABLE battery_product_data (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES products(id),
    chemistry VARCHAR(255) NOT NULL,
    nominal_voltage NUMERIC(19, 6) NOT NULL,
    capacity_ah NUMERIC(19, 6) NOT NULL,
    energy_wh NUMERIC(19, 6) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT uq_battery_product_data_product UNIQUE (product_id),
    CONSTRAINT ck_battery_product_data_nominal_voltage_positive CHECK (nominal_voltage > 0),
    CONSTRAINT ck_battery_product_data_capacity_ah_positive CHECK (capacity_ah > 0),
    CONSTRAINT ck_battery_product_data_energy_wh_positive CHECK (energy_wh > 0)
);

CREATE TABLE product_batches (
    id UUID PRIMARY KEY,
    product_id UUID NOT NULL REFERENCES products(id),
    batch_number VARCHAR(255) NOT NULL UNIQUE,
    manufactured_at DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_product_batches_product_id ON product_batches(product_id);

CREATE TABLE product_items (
    id UUID PRIMARY KEY,
    batch_id UUID NOT NULL REFERENCES product_batches(id),
    serial_number VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_product_items_batch_id ON product_items(batch_id);
