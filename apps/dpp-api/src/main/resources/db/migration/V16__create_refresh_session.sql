create table refresh_session (
    id UUID primary key,
    user_id UUID references users(id) not null on delete restrict,
    token_hash VARCHAR(255) not null UNIQUE,
    created_at TIMESTAMPTZ not null default current_timestamp,
    expires_at TIMESTAMPTZ not null,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT chk_refresh_session_expiry
        CHECK (expires_at > created_at)
)