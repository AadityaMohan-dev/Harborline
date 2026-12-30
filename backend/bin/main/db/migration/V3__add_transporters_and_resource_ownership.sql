CREATE TABLE transporters (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    name_key VARCHAR(128) NOT NULL UNIQUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

INSERT INTO transporters (id, name, name_key, created_at) VALUES
    ('TRN-COASTAL', 'Coastal Haulage', 'coastal haulage', TIMESTAMP WITH TIME ZONE '2026-12-30 00:00:00+00'),
    ('TRN-WESTERN', 'Western Freight', 'western freight', TIMESTAMP WITH TIME ZONE '2026-12-30 00:00:00+00'),
    ('TRN-METRO', 'Metro Logistics', 'metro logistics', TIMESTAMP WITH TIME ZONE '2026-12-30 00:00:00+00');

ALTER TABLE trucks ADD COLUMN transporter_id VARCHAR(64);
ALTER TABLE trucks ADD COLUMN vehicle_registration_key VARCHAR(32);

UPDATE trucks
SET transporter_id = CASE transporter_name
    WHEN 'Coastal Haulage' THEN 'TRN-COASTAL'
    WHEN 'Western Freight' THEN 'TRN-WESTERN'
    WHEN 'Metro Logistics' THEN 'TRN-METRO'
END;
UPDATE trucks SET vehicle_registration_key = LOWER(vehicle_registration);

ALTER TABLE trucks ALTER COLUMN transporter_id SET NOT NULL;
ALTER TABLE trucks ALTER COLUMN vehicle_registration_key SET NOT NULL;
ALTER TABLE trucks ADD CONSTRAINT fk_trucks_transporter
    FOREIGN KEY (transporter_id) REFERENCES transporters(id);
ALTER TABLE trucks ADD CONSTRAINT uq_trucks_registration_key UNIQUE (vehicle_registration_key);
ALTER TABLE trucks DROP COLUMN transporter_name;

ALTER TABLE drivers ADD COLUMN transporter_id VARCHAR(64);

UPDATE drivers
SET transporter_id = CASE id
    WHEN 'DRV-71' THEN 'TRN-COASTAL'
    WHEN 'DRV-72' THEN 'TRN-WESTERN'
    WHEN 'DRV-73' THEN 'TRN-METRO'
    WHEN 'DRV-74' THEN 'TRN-COASTAL'
END;

ALTER TABLE drivers ALTER COLUMN transporter_id SET NOT NULL;
ALTER TABLE drivers ADD CONSTRAINT fk_drivers_transporter
    FOREIGN KEY (transporter_id) REFERENCES transporters(id);
