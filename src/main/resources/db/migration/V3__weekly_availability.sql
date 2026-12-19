ALTER TABLE clinic ADD COLUMN time_zone varchar(64) NOT NULL DEFAULT 'America/Mexico_City';

CREATE TABLE weekly_interval (
    id uuid PRIMARY KEY,
    dentist_id uuid NOT NULL REFERENCES dentist(id),
    weekday integer NOT NULL CHECK (weekday BETWEEN 1 AND 7),
    starts_at time NOT NULL,
    ends_at time NOT NULL,
    CHECK (starts_at < ends_at),
    CHECK (extract(second FROM starts_at) = 0 AND extract(second FROM ends_at) = 0)
);
CREATE INDEX weekly_interval_directory ON weekly_interval (dentist_id, weekday, starts_at);
