-- Never infer a published payload from historical snapshots.
-- Legacy records remain protected by their existing foreign keys.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM passport_versions) THEN
        RAISE WARNING 'passport_versions contains historical data and is preserved. Explicit migration, export or approved cleanup is required before a later removal.';
    END IF;
    IF EXISTS (SELECT 1 FROM passports WHERE status <> 'DRAFT') THEN
        RAISE EXCEPTION 'Legacy VALIDATED/PUBLISHED passports require an explicit status/data migration before V13; no historical version is automatically published.';
    END IF;
END $$;

ALTER TABLE passports
    ADD COLUMN published_data JSONB,
    ADD COLUMN published_schema_version_id UUID REFERENCES passport_schema_versions(id),
    ADD COLUMN published_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_passports_published_object
        CHECK (published_data IS NULL OR jsonb_typeof(published_data) = 'object'),
    ADD CONSTRAINT ck_passports_publication_consistent CHECK (
        (published_data IS NULL AND published_schema_version_id IS NULL AND published_at IS NULL
            AND status IN ('DRAFT', 'VALIDATED'))
        OR
        (published_data IS NOT NULL AND published_schema_version_id IS NOT NULL AND published_at IS NOT NULL
            AND status = 'PUBLISHED')
    );

ALTER TABLE passport_drafts
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    ADD COLUMN validated_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_passport_drafts_validation_consistent CHECK (
        (status = 'DRAFT' AND validated_at IS NULL)
        OR (status = 'VALIDATED' AND validated_at IS NOT NULL)
    );

CREATE INDEX idx_passports_published_schema_version ON passports(published_schema_version_id);
CREATE INDEX idx_passport_drafts_passport_status ON passport_drafts(passport_id, status);

-- passport_versions is intentionally retained, even when empty.
-- A separately reviewed migration may drop it after legacy-data handling.
