package mx.nexbook.dental.clinical;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class TreatmentService {
    record Summary(UUID id, String title, String patientName, boolean quoted, BigDecimal total, BigDecimal paid, BigDecimal balance) {}
    record Line(String name, BigDecimal unitPrice, int quantity) {}
    record Payment(UUID reference, BigDecimal amount, OffsetDateTime paidAt) {}
    record Detail(Summary summary, List<Line> lines, List<Payment> payments) {}
    private static final String SUMMARY = "select id,title,patient_name,quoted,total,paid,balance from plan_balance where clinic_id = ?";
    private final JdbcClient db;
    private final ClinicalRecordService records;

    TreatmentService(JdbcClient db, ClinicalRecordService records) {
        this.db = db;
        this.records = records;
    }

    @Transactional
    public UUID create(ClinicUser user, UUID patient, TreatmentController.Input input) {
        records.requireAccess(user, patient);
        UUID plan = UUID.randomUUID();
        db.sql("insert into treatment_plan(id,clinic_id,patient_id,author_id,title) values (?,?,?,?,?)")
                .params(plan,user.clinicId(),patient,user.dentistId(),input.title().strip()).update();
        int position = 0;
        for (var line : input.lines()) {
            int count = db.sql("""
                    insert into treatment_line(plan_id,position,service_id,name,unit_price,quantity)
                    select ?, ?, id, name, price_mxn, ? from dental_service
                    where id = ? and clinic_id = ? and active and version = ?
                    """).params(plan, ++position, line.quantity(), line.serviceId(), user.clinicId(), line.version()).update();
            if (count == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Actualiza el catálogo de servicios");
        }
        return plan;
    }

    @Transactional
    public List<Summary> history(ClinicUser user, UUID patient) {
        records.requireAccess(user, patient);
        return db.sql(SUMMARY + " and patient_id = ? order by created_at desc,id").params(user.clinicId(),patient).query(Summary.class).list();
    }

    public List<Summary> list(UUID clinic) {
        return db.sql(SUMMARY + " order by created_at desc,id").param(clinic).query(Summary.class).list();
    }

    @Transactional
    public Detail clinicalDetail(ClinicUser user, UUID patient, UUID plan) {
        records.requireAccess(user, patient);
        db.sql("select id from treatment_plan where id = ? and patient_id = ? and clinic_id = ?")
                .params(plan,patient,user.clinicId()).query(UUID.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return detail(user.clinicId(),plan);
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Detail detail(UUID clinic, UUID plan) {
        var summary = db.sql(SUMMARY + " and id = ?").params(clinic,plan).query(Summary.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var lines = db.sql("select name,unit_price,quantity from treatment_line where plan_id = ? order by position")
                .param(plan).query(Line.class).list();
        var payments = db.sql("select reference,amount,paid_at from plan_payment where plan_id = ? order by paid_at,reference")
                .param(plan).query(Payment.class).list();
        return new Detail(summary,lines,payments);
    }

    @Transactional
    public void quote(UUID clinic, UUID plan) {
        int updatedPlans = db.sql("update treatment_plan set quoted_at = coalesce(quoted_at,now()) where id = ? and clinic_id = ?")
                .params(plan, clinic).update();
        if (updatedPlans == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @Transactional
    public void pay(UUID clinic, UUID plan, UUID reference, BigDecimal amount) {
        boolean budgetIssued = db.sql("select quoted_at is not null from treatment_plan where id = ? and clinic_id = ? for update")
                .params(plan, clinic).query(Boolean.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!budgetIssued) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Emite el presupuesto primero");
        }
        var previousAmount = db.sql("select amount from plan_payment where plan_id = ? and reference = ?")
                .params(plan, reference).query(BigDecimal.class).optional();
        if (previousAmount.isPresent()) {
            if (previousAmount.get().compareTo(amount) != 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
            return;
        }
        BigDecimal outstandingBalance = db.sql("select balance from plan_balance where id = ?")
                .param(plan).query(BigDecimal.class).single();
        if (amount.compareTo(outstandingBalance) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El abono supera el saldo");
        }
        db.sql("insert into plan_payment(plan_id,reference,amount) values (?,?,?)")
                .params(plan, reference, amount).update();
    }
}
