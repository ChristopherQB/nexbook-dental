ALTER TABLE dentist ADD CONSTRAINT dentist_clinic_key UNIQUE (id, clinic_id);
ALTER TABLE patient ADD CONSTRAINT patient_clinic_key UNIQUE (id, clinic_id);

CREATE TABLE appointment (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    dentist_id uuid NOT NULL,
    patient_id uuid NOT NULL,
    visit_date date NOT NULL,
    starts_at time NOT NULL,
    ends_at time NOT NULL,
    cancelled boolean NOT NULL DEFAULT false,
    CHECK (starts_at < ends_at),
    FOREIGN KEY (dentist_id, clinic_id) REFERENCES dentist (id, clinic_id),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES patient (id, clinic_id)
);
CREATE INDEX appointment_daily ON appointment (clinic_id, visit_date, starts_at);
CREATE INDEX appointment_patient_time ON appointment (patient_id, visit_date) WHERE NOT cancelled;
CREATE INDEX appointment_dentist_time ON appointment (dentist_id, visit_date) WHERE NOT cancelled;
