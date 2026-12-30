CREATE TABLE app_users (
    id VARCHAR(36) PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    email_key VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(32) NOT NULL CHECK (role IN (
        'ADMIN', 'DISPATCHER', 'FLEET_MANAGER', 'TRANSPORTER_OPERATOR', 'CUSTOMER_READ_ONLY'
    )),
    transporter_id VARCHAR(64),
    customer_name VARCHAR(128),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_app_users_transporter FOREIGN KEY (transporter_id) REFERENCES transporters(id),
    CONSTRAINT ck_app_users_scope CHECK (
        (role = 'TRANSPORTER_OPERATOR' AND transporter_id IS NOT NULL AND customer_name IS NULL)
        OR (role = 'CUSTOMER_READ_ONLY' AND transporter_id IS NULL AND customer_name IS NOT NULL)
        OR (role IN ('ADMIN', 'DISPATCHER', 'FLEET_MANAGER')
            AND transporter_id IS NULL AND customer_name IS NULL)
    )
);

CREATE INDEX idx_app_users_enabled_role ON app_users (role, enabled);
