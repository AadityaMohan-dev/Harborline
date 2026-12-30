ALTER TABLE containers ADD COLUMN eta_updated_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE containers ADD COLUMN eta_source VARCHAR(32);

ALTER TABLE container_status_events ADD COLUMN milestone VARCHAR(32);
ALTER TABLE container_status_events ADD COLUMN note VARCHAR(1000);
ALTER TABLE container_status_events ADD COLUMN actor_role VARCHAR(32);

ALTER TABLE app_users ADD COLUMN email_enabled BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE notification_outbox (
    id VARCHAR(64) PRIMARY KEY,
    recipient_user_id VARCHAR(36) NOT NULL REFERENCES app_users(id),
    recipient_email VARCHAR(254) NOT NULL,
    container_id VARCHAR(64) NOT NULL REFERENCES containers(id),
    container_number VARCHAR(32) NOT NULL,
    shipment_reference VARCHAR(64) NOT NULL,
    milestone VARCHAR(32) NOT NULL CHECK (milestone IN ('RELEASED', 'DELAYED', 'IN_TRANSIT')),
    eta_at TIMESTAMP WITH TIME ZONE,
    note VARCHAR(1000),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'FAILED', 'SENT', 'CANCELLED')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    sent_at TIMESTAMP WITH TIME ZONE,
    last_error VARCHAR(255)
);

CREATE INDEX idx_notification_outbox_delivery
    ON notification_outbox (status, next_attempt_at, created_at);
CREATE INDEX idx_notification_outbox_recipient
    ON notification_outbox (recipient_user_id, status);
