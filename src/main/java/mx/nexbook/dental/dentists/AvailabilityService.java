package mx.nexbook.dental.dentists;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AvailabilityService {
    private final DentistRepository dentists;
    private final WeeklyIntervalRepository intervals;

    AvailabilityService(DentistRepository dentists, WeeklyIntervalRepository intervals) {
        this.dentists = dentists;
        this.intervals = intervals;
    }

    @Transactional(readOnly = true)
    public List<WeeklyInterval.View> list(UUID clinic, UUID dentist) {
        if (!dentists.existsByIdAndClinicIdAndActiveTrue(dentist, clinic)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return intervals.findByDentistIdOrderByWeekdayAscStartsAtAsc(dentist)
                .stream().map(WeeklyInterval::view).toList();
    }

    @Transactional
    public WeeklyInterval.View add(UUID clinic, UUID dentist, int weekday, LocalTime start, LocalTime end) {
        lockActiveDentist(clinic, dentist);
        if (!start.isBefore(end)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El fin debe ser posterior al inicio");
        }
        if (intervals.overlaps(dentist, weekday, start, end)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un horario en esa franja");
        }
        return intervals.save(new WeeklyInterval(dentist, weekday, start, end)).view();
    }

    @Transactional
    public void remove(UUID clinic, UUID dentist, UUID id) {
        lockActiveDentist(clinic, dentist);
        if (intervals.remove(dentist, id) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private void lockActiveDentist(UUID clinic, UUID dentist) {
        dentists.lockActive(clinic, dentist).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void requireBookingWindow(UUID clinic, UUID dentist, int day, LocalTime start, LocalTime end) {
        lockActiveDentist(clinic, dentist);
        if (!intervals.covers(dentist, day, start, end)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cita queda fuera de la disponibilidad");
        }
    }
}
