CREATE TABLE tooth_observation (
    clinic_id uuid NOT NULL,
    patient_id uuid NOT NULL,
    tooth varchar(2) NOT NULL CHECK (tooth ~ '^([1-4][1-8]|[5-8][1-5])$'),
    revision integer NOT NULL CHECK (revision > 0),
    finding varchar(20) NOT NULL CHECK (finding IN ('NO_FINDING', 'OBSERVATION', 'RESTORATION', 'ABSENT')),
    detail varchar(1000) NOT NULL,
    author_id uuid NOT NULL,
    recorded_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (clinic_id, patient_id, tooth, revision),
    FOREIGN KEY (patient_id, clinic_id) REFERENCES patient (id, clinic_id),
    FOREIGN KEY (author_id, clinic_id) REFERENCES dentist (id, clinic_id)
);
