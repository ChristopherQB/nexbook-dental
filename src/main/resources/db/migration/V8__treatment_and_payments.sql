CREATE TABLE treatment_plan (
    id uuid PRIMARY KEY,
    clinic_id uuid NOT NULL REFERENCES clinic(id),
    patient_id uuid NOT NULL,
    author_id uuid NOT NULL,
    title varchar(120) NOT NULL CHECK (btrim(title) <> ''),
    created_at timestamptz NOT NULL DEFAULT now(),
    quoted_at timestamptz,
    FOREIGN KEY (patient_id, clinic_id) REFERENCES patient(id, clinic_id),
    FOREIGN KEY (author_id, clinic_id) REFERENCES dentist(id, clinic_id)
);
CREATE INDEX treatment_clinic_date ON treatment_plan (clinic_id, created_at DESC);
CREATE TABLE treatment_line (
    plan_id uuid NOT NULL REFERENCES treatment_plan(id),
    position integer NOT NULL,
    service_id uuid NOT NULL REFERENCES dental_service(id),
    name varchar(120) NOT NULL,
    unit_price numeric(12,2) NOT NULL CHECK (unit_price >= 0),
    quantity integer NOT NULL CHECK (quantity BETWEEN 1 AND 999),
    PRIMARY KEY (plan_id, position)
);
CREATE TABLE plan_payment (
    plan_id uuid NOT NULL REFERENCES treatment_plan(id),
    reference uuid NOT NULL,
    amount numeric(16,2) NOT NULL CHECK (amount > 0),
    paid_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (plan_id, reference)
);
CREATE VIEW plan_balance AS
SELECT p.id, p.clinic_id, p.patient_id, p.title, pat.name AS patient_name, p.quoted_at IS NOT NULL AS quoted,
       p.created_at, t.total, paid.amount AS paid, t.total - paid.amount AS balance
FROM treatment_plan p JOIN patient pat ON pat.id = p.patient_id
CROSS JOIN LATERAL (SELECT sum(l.unit_price * l.quantity) AS total FROM treatment_line l WHERE l.plan_id = p.id) t
CROSS JOIN LATERAL (SELECT coalesce(sum(amount), 0) AS amount FROM plan_payment WHERE plan_id = p.id) paid;
