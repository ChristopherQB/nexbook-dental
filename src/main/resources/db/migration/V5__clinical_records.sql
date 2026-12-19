ALTER TABLE clinic_account ADD COLUMN dentist_id uuid;
ALTER TABLE clinic_account DROP CONSTRAINT clinic_account_role_check;
ALTER TABLE clinic_account ADD CONSTRAINT clinic_account_role_check CHECK (
    (role IN ('ADMIN', 'RECEPTION') AND dentist_id IS NULL)
    OR (role = 'DENTIST' AND dentist_id IS NOT NULL)
);
ALTER TABLE clinic_account ADD UNIQUE (dentist_id);
ALTER TABLE clinic_account ADD FOREIGN KEY (dentist_id, clinic_id) REFERENCES dentist (id, clinic_id);

CREATE TABLE clinical_note (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    patient_id uuid NOT NULL,
    author_id uuid NOT NULL,
    recorded_at timestamptz NOT NULL DEFAULT now(),
    body varchar(4000) NOT NULL CHECK (btrim(body) <> ''),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES patient (id, clinic_id),
    FOREIGN KEY (author_id, clinic_id) REFERENCES dentist (id, clinic_id)
);
CREATE INDEX clinical_note_history ON clinical_note (clinic_id, patient_id, recorded_at DESC, id DESC);
