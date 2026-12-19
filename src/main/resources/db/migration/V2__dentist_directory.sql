CREATE TABLE dentist (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    name varchar(120) NOT NULL CHECK (btrim(name) <> ''),
    active boolean NOT NULL DEFAULT true
);
CREATE INDEX dentist_by_clinic_name ON dentist (clinic_id, active DESC, lower(name), id);
