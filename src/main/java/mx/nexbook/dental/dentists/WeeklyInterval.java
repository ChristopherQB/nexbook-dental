package mx.nexbook.dental.dentists;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.LocalTime;
import java.util.UUID;

@Entity
class WeeklyInterval {
    @Id
    private UUID id;
    private UUID dentistId;
    private int weekday;
    private LocalTime startsAt;
    private LocalTime endsAt;

    protected WeeklyInterval() {}

    WeeklyInterval(UUID dentistId, int weekday, LocalTime startsAt, LocalTime endsAt) {
        this.id = UUID.randomUUID();
        this.dentistId = dentistId;
        this.weekday = weekday;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    record View(UUID id, int weekday, String startsAt, String endsAt) {}

    View view() { return new View(id, weekday, startsAt.toString(), endsAt.toString()); }
}
