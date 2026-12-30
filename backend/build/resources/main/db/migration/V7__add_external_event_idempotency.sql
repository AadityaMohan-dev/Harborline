ALTER TABLE container_status_events ADD COLUMN source_event_id VARCHAR(128);

CREATE UNIQUE INDEX uq_status_event_source_event
    ON container_status_events (source, source_event_id);
