CREATE TABLE clinic (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL CHECK (btrim(name) <> '')
);

CREATE TABLE clinic_account (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    email varchar(254) NOT NULL UNIQUE CHECK (email = lower(email)),
    password_hash varchar(255) NOT NULL,
    role varchar(20) NOT NULL CHECK (role IN ('ADMIN', 'RECEPTION'))
);
CREATE INDEX clinic_account_by_clinic ON clinic_account (clinic_id);

CREATE TABLE patient (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    name varchar(120) NOT NULL CHECK (btrim(name) <> ''),
    phone varchar(25) NOT NULL DEFAULT '',
    created_at timestamptz NOT NULL,
    version bigint NOT NULL
);
CREATE INDEX patient_directory ON patient (clinic_id, created_at DESC, id DESC);
