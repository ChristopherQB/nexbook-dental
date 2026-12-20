CREATE TABLE dental_service (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    name varchar(120) NOT NULL CHECK (btrim(name) <> ''),
    price_mxn numeric(12,2) NOT NULL CHECK (price_mxn >= 0),
    active boolean NOT NULL DEFAULT true,
    version bigint NOT NULL DEFAULT 0
);
CREATE INDEX dental_service_directory ON dental_service (clinic_id, active, lower(name));
