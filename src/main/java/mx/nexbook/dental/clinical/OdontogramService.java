package mx.nexbook.dental.clinical;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class OdontogramService {
    enum Finding { NO_FINDING, OBSERVATION, RESTORATION, ABSENT }
    record Observation(String tooth, int revision, Finding finding, String detail, String author, Instant recordedAt) {}
    record History(List<Observation> items, boolean hasNext) {}

    private static final int PAGE_SIZE = 15;
    private static final String FIELDS = """
            o.tooth, o.revision, o.finding, o.detail, d.name as author, o.recorded_at
            from tooth_observation o join dentist d on d.id = o.author_id
            where o.clinic_id = ? and o.patient_id = ?
            """;
    private static final RowMapper<Observation> MAPPER = (row, index) ->
            new Observation(row.getString("tooth"), row.getInt("revision"), Finding.valueOf(row.getString("finding")),
                    row.getString("detail"), row.getString("author"), row.getTimestamp("recorded_at").toInstant());

    private final ClinicalRecordService records;
    private final JdbcClient db;

    OdontogramService(ClinicalRecordService records, JdbcClient db) {
        this.records = records;
        this.db = db;
    }

    @Transactional
    public List<Observation> current(ClinicUser user, UUID patient) {
        records.requireAccess(user, patient);
        return db.sql("select distinct on (o.tooth) " + FIELDS + " order by o.tooth, o.revision desc")
                .params(user.clinicId(), patient).query(MAPPER).list();
    }

    @Transactional
    public History history(ClinicUser user, UUID patient, String tooth, int page) {
        records.requireAccess(user, patient);
        var rows = db.sql("select " + FIELDS + " and o.tooth = ? order by o.revision desc limit ? offset ?")
                .params(user.clinicId(), patient, tooth, PAGE_SIZE + 1, page * PAGE_SIZE).query(MAPPER).list();
        return new History(rows.stream().limit(PAGE_SIZE).toList(), rows.size() > PAGE_SIZE);
    }

    @Transactional
    public void append(ClinicUser user, UUID patient, String tooth, Finding finding, String detail, int previous) {
        records.requireAccess(user, patient);
        int inserted = db.sql("""
                insert into tooth_observation (clinic_id, patient_id, tooth, revision, finding, detail, author_id)
                select :clinic, :patient, :tooth, :next, :finding, :detail, :author
                where :previous = (select coalesce(max(revision), 0) from tooth_observation
                                   where clinic_id = :clinic and patient_id = :patient and tooth = :tooth)
                on conflict (clinic_id, patient_id, tooth, revision) do nothing
                """).param("clinic", user.clinicId()).param("patient", patient).param("tooth", tooth)
                .param("previous", previous).param("next", previous + 1).param("finding", finding.name())
                .param("detail", detail.strip()).param("author", user.dentistId()).update();
        if (inserted == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "La pieza tiene otra revisión");
    }
}
