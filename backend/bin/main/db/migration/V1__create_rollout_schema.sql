CREATE TABLE containers (
    id VARCHAR(64) PRIMARY KEY,
    container_number VARCHAR(32) NOT NULL UNIQUE,
    shipment_reference VARCHAR(64) NOT NULL,
    customer_name VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL,
    location_code VARCHAR(32) NOT NULL,
    location_name VARCHAR(128) NOT NULL,
    location_type VARCHAR(32) NOT NULL,
    last_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status_source VARCHAR(128) NOT NULL,
    dwell_hours DOUBLE PRECISION NOT NULL,
    eta_at TIMESTAMP WITH TIME ZONE,
    equipment_type VARCHAR(32) NOT NULL
);

CREATE TABLE trucks (
    id VARCHAR(64) PRIMARY KEY,
    vehicle_registration VARCHAR(32) NOT NULL,
    transporter_name VARCHAR(128) NOT NULL,
    current_location VARCHAR(32) NOT NULL,
    distance_km DOUBLE PRECISION NOT NULL,
    equipment_type VARCHAR(32) NOT NULL,
    available BOOLEAN NOT NULL,
    available_from TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE drivers (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    available BOOLEAN NOT NULL,
    available_from TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE SEQUENCE assignment_id_seq START WITH 5001;

CREATE TABLE assignments (
    id VARCHAR(64) PRIMARY KEY,
    container_id VARCHAR(64) NOT NULL REFERENCES containers(id),
    truck_id VARCHAR(64) NOT NULL REFERENCES trucks(id),
    driver_id VARCHAR(64) NOT NULL REFERENCES drivers(id),
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_assignment_container UNIQUE (container_id),
    CONSTRAINT uq_assignment_truck UNIQUE (truck_id),
    CONSTRAINT uq_assignment_driver UNIQUE (driver_id)
);

CREATE TABLE container_status_events (
    id VARCHAR(96) PRIMARY KEY,
    container_id VARCHAR(64) NOT NULL REFERENCES containers(id),
    status VARCHAR(32) NOT NULL,
    location_code VARCHAR(32) NOT NULL,
    location_name VARCHAR(128) NOT NULL,
    location_type VARCHAR(32) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL,
    source VARCHAR(128) NOT NULL
);

CREATE INDEX idx_status_events_container_time
    ON container_status_events (container_id, occurred_at);
