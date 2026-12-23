package mx.nexbook.dental.clinical;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class ClinicalRecordService {
    private static final int PAGE_SIZE = 15;
    private final JdbcClient db;

    ClinicalRecordService(JdbcClient db) { this.db = db; }

    record Note(UUID id, String author, Instant recordedAt, String body) {}
    record History(List<Note> notes, boolean hasNext) {}

    @Transactional
    public History history(ClinicUser user, UUID patient, int page) {
        requireAccess(user, patient);
        int offset = page * PAGE_SIZE;
        // Fetch one extra row to determine whether another page exists.
        int fetchLimit = PAGE_SIZE + 1;
        List<Note> notes = db.sql("""
                select n.id, d.name, n.recorded_at, n.body
                from clinical_note n join dentist d on d.id = n.author_id
                where n.clinic_id = ? and n.patient_id = ?
                order by n.recorded_at desc, n.id desc limit ? offset ?
                """).params(user.clinicId(), patient, fetchLimit, offset)
                .query((row, i) -> new Note(row.getObject("id", UUID.class), row.getString("name"),
                        row.getTimestamp("recorded_at").toInstant(), row.getString("body"))).list();
        boolean hasNext = notes.size() > PAGE_SIZE;
        return new History(notes.stream().limit(PAGE_SIZE).toList(), hasNext);
    }

    @Transactional
    public void append(ClinicUser user, UUID patient, String body) {
        requireAccess(user, patient);
        db.sql("insert into clinical_note (id, clinic_id, patient_id, author_id, body) values (?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), user.clinicId(), patient, user.dentistId(), body.strip()).update();
    }

    void requireAccess(ClinicUser user, UUID patient) {
        db.sql("select id from dentist where id = ? and clinic_id = ? and active for share")
                .param(user.dentistId()).param(user.clinicId()).query(UUID.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        db.sql("select id from patient where id = ? and clinic_id = ?")
                .param(patient).param(user.clinicId()).query(UUID.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
