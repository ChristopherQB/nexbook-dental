CREATE TABLE material (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    name varchar(120) NOT NULL,
    stock integer NOT NULL DEFAULT 0 CHECK (stock BETWEEN 0 AND 1000000)
);
CREATE INDEX material_directory ON material(clinic_id, name);
CREATE TABLE stock_movement (
    material_id uuid NOT NULL REFERENCES material(id),
    reference uuid NOT NULL,
    delta integer NOT NULL CHECK (delta <> 0),
    reason varchar(200) NOT NULL,
    actor varchar(254) NOT NULL,
    recorded_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (material_id, reference)
);
CREATE TABLE lab_order (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    supplier varchar(120) NOT NULL,
    description varchar(200) NOT NULL,
    stage varchar(12) NOT NULL DEFAULT 'REQUESTED' CHECK (stage IN ('REQUESTED','RECEIVED','DELIVERED')),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX lab_directory ON lab_order(clinic_id, created_at DESC);
