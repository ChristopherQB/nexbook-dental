package mx.nexbook.dental.agenda;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.dentists.AvailabilityService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class AgendaService {
    private final JdbcClient db;
    private final AvailabilityService availability;

    AgendaService(JdbcClient db, AvailabilityService availability) {
        this.db = db;
        this.availability = availability;
    }

    @Transactional(readOnly = true)
    public List<AppointmentView> day(UUID clinic, LocalDate date) {
        return db.sql("""
                select a.id, a.visit_date, a.starts_at, a.ends_at, d.name as dentist, p.name as patient, a.cancelled
                from appointment a join dentist d on d.id = a.dentist_id join patient p on p.id = a.patient_id
                where a.clinic_id = :clinic and a.visit_date = :date
                order by a.starts_at, lower(d.name), a.id
                """).param("clinic", clinic).param("date", date)
                .query((row, index) -> new AppointmentView(row.getObject("id", UUID.class),
                        row.getObject("visit_date", LocalDate.class), row.getObject("starts_at", LocalTime.class).toString(),
                        row.getObject("ends_at", LocalTime.class).toString(), row.getString("dentist"),
                        row.getString("patient"), row.getBoolean("cancelled"))).list();
    }

    @Transactional
    public UUID book(UUID clinic, UUID dentist, UUID patient, LocalDate date, LocalTime start, LocalTime end) {
        String zone = db.sql("select time_zone from clinic where id = ?").param(clinic).query(String.class).single();
        if (!start.isBefore(end) || !date.atTime(start).isAfter(LocalDateTime.now(ZoneId.of(zone)))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revisa la fecha y las horas de la cita");
        }
        availability.requireBookingWindow(clinic, dentist, date.getDayOfWeek().getValue(), start, end);
        // Lock order is always dentist, then patient, including when multiple dentists share a patient.
        db.sql("select id from patient where id = ? and clinic_id = ? for update")
                .param(patient).param(clinic).query(UUID.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean overlappingAppointmentExists = db.sql("""
                select exists(select 1 from appointment where clinic_id = :clinic and visit_date = :date
                    and not cancelled and (patient_id = :patient or dentist_id = :dentist)
                    and starts_at < :end and :start < ends_at)
                """).param("clinic", clinic).param("date", date).param("patient", patient).param("dentist", dentist)
                .param("start", start).param("end", end).query(Boolean.class).single();
        if (overlappingAppointmentExists) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El paciente o el odontólogo ya tiene cita");
        }
        UUID id = UUID.randomUUID();
        db.sql("""
                insert into appointment (id, clinic_id, dentist_id, patient_id, visit_date, starts_at, ends_at)
                values (?, ?, ?, ?, ?, ?, ?)
                """).params(id, clinic, dentist, patient, date, start, end).update();
        return id;
    }

    @Transactional
    public void cancel(UUID clinic, UUID id) {
        int affected = db.sql("update appointment set cancelled = true where id = ? and clinic_id = ?")
                .param(id).param(clinic).update();
        if (affected == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
