CREATE TABLE bulk_import_jobs (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id),
    created_by UUID NOT NULL REFERENCES users(id),
    category_id UUID NOT NULL REFERENCES product_categories(id),
    schema_version_id UUID NOT NULL REFERENCES passport_schema_versions(id),
    mapping JSONB NOT NULL,
    file_reference VARCHAR(255) NOT NULL,
    status VARCHAR(255) NOT NULL DEFAULT 'QUEUED',
    total_rows INTEGER,
    processed_rows INTEGER NOT NULL DEFAULT 0,
    error_code VARCHAR(255),
    attempt_count INTEGER NOT NULL DEFAULT 0,
    lease_until TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT ck_bulk_import_jobs_mapping_object
        CHECK (jsonb_typeof(mapping) = 'object' AND mapping <> '{}'::jsonb),
    CONSTRAINT ck_bulk_import_jobs_file_reference_not_blank
        CHECK (file_reference ~ '[^[:space:]]'),
    CONSTRAINT ck_bulk_import_jobs_status
        CHECK (status IN ('QUEUED', 'RUNNING', 'COMPLETED', 'FAILED')),
    CONSTRAINT ck_bulk_import_jobs_total_rows
        CHECK (total_rows IS NULL OR total_rows >= 0),
    CONSTRAINT ck_bulk_import_jobs_processed_rows
        CHECK (processed_rows >= 0 AND (total_rows IS NULL OR processed_rows <= total_rows)),
    CONSTRAINT ck_bulk_import_jobs_attempt_count CHECK (attempt_count >= 0),
    CONSTRAINT ck_bulk_import_jobs_version CHECK (version >= 0),
    CONSTRAINT ck_bulk_import_jobs_error_code_not_blank
        CHECK (error_code IS NULL OR error_code ~ '[^[:space:]]'),
    CONSTRAINT ck_bulk_import_jobs_state_metadata CHECK (
        (status = 'QUEUED' AND started_at IS NULL AND completed_at IS NULL
            AND lease_until IS NULL AND error_code IS NULL)
        OR (status = 'RUNNING' AND started_at IS NOT NULL AND completed_at IS NULL
            AND lease_until IS NOT NULL AND lease_until > started_at
            AND error_code IS NULL AND attempt_count > 0)
        OR (status = 'COMPLETED' AND started_at IS NOT NULL AND completed_at IS NOT NULL
            AND lease_until IS NULL AND error_code IS NULL AND attempt_count > 0)
        OR (status = 'FAILED' AND started_at IS NOT NULL AND completed_at IS NOT NULL
            AND lease_until IS NULL AND error_code IS NOT NULL AND attempt_count > 0)
    )
);

CREATE INDEX idx_bulk_import_jobs_organization_created
    ON bulk_import_jobs(organization_id, created_at DESC);
CREATE INDEX idx_bulk_import_jobs_created_by ON bulk_import_jobs(created_by);
CREATE INDEX idx_bulk_import_jobs_category ON bulk_import_jobs(category_id);
CREATE INDEX idx_bulk_import_jobs_schema_version ON bulk_import_jobs(schema_version_id);
CREATE INDEX idx_bulk_import_jobs_queued_created
    ON bulk_import_jobs(created_at, id) WHERE status = 'QUEUED';
CREATE INDEX idx_bulk_import_jobs_running_lease
    ON bulk_import_jobs(lease_until) WHERE status = 'RUNNING';
