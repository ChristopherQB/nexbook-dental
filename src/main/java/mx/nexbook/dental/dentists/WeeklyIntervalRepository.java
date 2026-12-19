package mx.nexbook.dental.dentists;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface WeeklyIntervalRepository extends Repository<WeeklyInterval, UUID> {
    WeeklyInterval save(WeeklyInterval slot);
    List<WeeklyInterval> findByDentistIdOrderByWeekdayAscStartsAtAsc(UUID dentistId);

    @Query("""
            select count(w) > 0 from WeeklyInterval w
            where w.dentistId = :dentistId and w.weekday = :weekday
            and w.startsAt < :endsAt and :startsAt < w.endsAt
            """)
    boolean overlaps(UUID dentistId, int weekday, LocalTime startsAt, LocalTime endsAt);

    @Query("""
            select count(w) > 0 from WeeklyInterval w
            where w.dentistId = :dentist and w.weekday = :day
            and w.startsAt <= :start and :end <= w.endsAt
            """)
    boolean covers(UUID dentist, int day, LocalTime start, LocalTime end);

    @Modifying
    @Query("delete from WeeklyInterval w where w.id = :id and w.dentistId = :dentistId")
    int remove(UUID dentistId, UUID id);
}
