CREATE TABLE gate_windows (
    id VARCHAR(64) PRIMARY KEY,
    location_code VARCHAR(32) NOT NULL,
    gate_code VARCHAR(32) NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    capacity INTEGER NOT NULL,
    CONSTRAINT ck_gate_windows_capacity CHECK (capacity BETWEEN 1 AND 200),
    CONSTRAINT ck_gate_windows_time_order CHECK (ends_at > starts_at)
);

CREATE INDEX idx_gate_windows_location_gate_time
    ON gate_windows (location_code, gate_code, starts_at, ends_at);

CREATE TABLE appointments (
    id VARCHAR(64) PRIMARY KEY,
    assignment_id VARCHAR(64) NOT NULL REFERENCES assignments(id),
    active_assignment_id VARCHAR(64) UNIQUE REFERENCES assignments(id),
    gate_window_id VARCHAR(64) NOT NULL REFERENCES gate_windows(id),
    status VARCHAR(16) NOT NULL CHECK (status IN ('BOOKED', 'CANCELLED')),
    booked_by VARCHAR(254) NOT NULL,
    booked_at TIMESTAMP WITH TIME ZONE NOT NULL,
    cancelled_by VARCHAR(254),
    cancelled_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_appointments_active_assignment CHECK (
        (status = 'BOOKED' AND active_assignment_id = assignment_id
            AND cancelled_by IS NULL AND cancelled_at IS NULL)
        OR (status = 'CANCELLED' AND active_assignment_id IS NULL
            AND cancelled_by IS NOT NULL AND cancelled_at IS NOT NULL)
    )
);

CREATE INDEX idx_appointments_window_status
    ON appointments (gate_window_id, status);
CREATE INDEX idx_appointments_assignment_status
    ON appointments (assignment_id, status);
