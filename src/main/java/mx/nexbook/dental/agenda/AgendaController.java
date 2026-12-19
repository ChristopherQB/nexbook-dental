package mx.nexbook.dental.agenda;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/appointments")
class AgendaController {
    private static final String HH_MM = "([01][0-9]|2[0-3]):[0-5][0-9]";
    record Booking(@NotNull UUID dentistId, @NotNull UUID patientId, @NotNull LocalDate date,
                   @NotNull @Pattern(regexp = HH_MM) String startsAt,
                   @NotNull @Pattern(regexp = HH_MM) String endsAt) {}
    record Confirmation(UUID id) {}

    private final AgendaService agenda;

    AgendaController(AgendaService agenda) { this.agenda = agenda; }

    @GetMapping
    List<AppointmentView> day(@AuthenticationPrincipal ClinicUser user, @RequestParam LocalDate date) {
        return agenda.day(user.clinicId(), date);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Confirmation book(@AuthenticationPrincipal ClinicUser user, @Valid @RequestBody Booking booking) {
        UUID id = agenda.book(user.clinicId(), booking.dentistId(), booking.patientId(), booking.date(),
                LocalTime.parse(booking.startsAt()), LocalTime.parse(booking.endsAt()));
        return new Confirmation(id);
    }

    @PutMapping("/{id}/cancelled")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID id) {
        agenda.cancel(user.clinicId(), id);
    }
}
