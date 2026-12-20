package mx.nexbook.dental.audit;

import jakarta.validation.constraints.Min;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/audit")
class AuditController {
    record Event(long id, UUID actorId, String actor, String method, String route, int status, OffsetDateTime recordedAt) {}
    record History(List<Event> items, Long nextBefore) {}
    private static final int PAGE_SIZE = 25;
    private final JdbcClient db;

    AuditController(JdbcClient db) { this.db = db; }

    @GetMapping
    History history(@AuthenticationPrincipal ClinicUser user,
                    @RequestParam(defaultValue = "9223372036854775807") @Min(1) long before) {
        var rows = db.sql("""
                select e.id,e.actor_id,a.email as actor,e.method,e.route,e.status,e.recorded_at
                from audit_event e join clinic_account a on a.id=e.actor_id and a.clinic_id=e.clinic_id
                where e.clinic_id=? and e.id<? order by e.id desc limit ?
                """).params(user.clinicId(), before, PAGE_SIZE + 1).query(Event.class).list();
        return new History(rows.stream().limit(PAGE_SIZE).toList(),
                rows.size() > PAGE_SIZE ? rows.get(PAGE_SIZE - 1).id() : null);
    }
}
