CREATE TABLE users (
    id UUID PRIMARY KEY,

    email VARCHAR(254) NOT NULL UNIQUE CONSTRAINT chk_users_email_normalized CHECK (email = LOWER(BTRIM(email))),
    password_hash VARCHAR(255) NOT NULL,

    email_verified_at TIMESTAMPTZ,

    first_name VARCHAR(100),
    last_name VARCHAR(100),
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP   NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP   NOT NULL,

    version BIGINT NOT NULL DEFAULT 0
    );

CREATE TABLE memberships (
    id UUID PRIMARY KEY,

    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    user_id UUID  NOT NULL REFERENCES users(id) ON DELETE RESTRICT,

    role VARCHAR(20) NOT NULL CONSTRAINT chk_memberships_role CHECK (role IN ('OWNER', 'ADMIN', 'EDITOR', 'VIEWER')) ,

    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP   NOT NULL,
    updated_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP   NOT NULL,


    UNIQUE (user_id, organization_id),
    version BIGINT NOT NULL DEFAULT 0
    );

CREATE INDEX idx_memberships_organization_id ON memberships(organization_id);