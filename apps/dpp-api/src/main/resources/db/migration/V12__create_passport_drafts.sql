CREATE TABLE passport_drafts (
    id UUID PRIMARY KEY,
    passport_id UUID NOT NULL REFERENCES passports(id),
    schema_version_id UUID NOT NULL REFERENCES passport_schema_versions(id),
    title VARCHAR(120) NOT NULL,
    data JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_passport_drafts_data_object CHECK (jsonb_typeof(data) = 'object'),
    CONSTRAINT ck_passport_drafts_title_not_blank CHECK (title ~ '[^[:space:]]')
);

CREATE INDEX idx_passport_drafts_passport_updated ON passport_drafts(passport_id, updated_at DESC);
CREATE INDEX idx_passport_drafts_schema_version ON passport_drafts(schema_version_id);
