ALTER TABLE collector_app ADD COLUMN log_format TEXT;

ALTER TABLE collector_heartbeat_app ADD COLUMN log_format_status TEXT;
ALTER TABLE collector_heartbeat_app ADD COLUMN formats TEXT NOT NULL DEFAULT '';
