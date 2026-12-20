CREATE TABLE audit_event (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    actor_id uuid NOT NULL REFERENCES clinic_account(id),
    method varchar(10) NOT NULL,
    route varchar(180) NOT NULL,
    status integer NOT NULL CHECK (status BETWEEN 200 AND 299),
    recorded_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_event_directory ON audit_event (clinic_id, id DESC);
