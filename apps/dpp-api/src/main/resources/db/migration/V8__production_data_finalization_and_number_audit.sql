ALTER TABLE product_batches ADD COLUMN production_data_finalized_at TIMESTAMPTZ;

CREATE TABLE number_correction_audit (
    id UUID PRIMARY KEY,
    target_type VARCHAR(30) NOT NULL CHECK (target_type IN ('PRODUCT_BATCH', 'PRODUCT_ITEM')),
    target_id UUID NOT NULL,
    organization_id UUID NOT NULL,
    product_id UUID NOT NULL,
    actor_user_id UUID NOT NULL,
    old_number VARCHAR(255) NOT NULL,
    new_number VARCHAR(255) NOT NULL,
    reason VARCHAR(1000) NOT NULL CHECK (length(btrim(reason)) > 0),
    corrected_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    previous_version BIGINT NOT NULL CHECK (previous_version >= 0),
    CHECK (old_number <> new_number)
);

CREATE INDEX idx_number_correction_audit_target
    ON number_correction_audit(target_type, target_id, corrected_at);

-- Keep historical records even if a batch, item or user is subsequently deleted.
-- Corrections are append-only; ordinary SQL updates/deletes are rejected as well.
CREATE FUNCTION reject_number_correction_audit_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Number correction audit is append-only';
END;
$$;

CREATE TRIGGER number_correction_audit_append_only
    BEFORE UPDATE OR DELETE ON number_correction_audit
    FOR EACH ROW EXECUTE FUNCTION reject_number_correction_audit_mutation();
