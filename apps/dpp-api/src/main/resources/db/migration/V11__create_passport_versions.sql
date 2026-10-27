CREATE TABLE passport_versions (
    id UUID PRIMARY KEY,
    passport_id UUID NOT NULL REFERENCES passports(id),
    schema_version_id UUID NOT NULL REFERENCES passport_schema_versions(id),
    version_number INTEGER NOT NULL,
    data JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_passport_versions_passport_number UNIQUE (passport_id, version_number),
    CONSTRAINT ck_passport_versions_number_positive CHECK (version_number > 0),
    CONSTRAINT ck_passport_versions_data_object CHECK (jsonb_typeof(data) = 'object')
);

CREATE INDEX idx_passport_versions_schema_version_id ON passport_versions(schema_version_id);
