package mx.nexbook.dental.dentists;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dentists/{dentist}/availability")
class AvailabilityController {
    private static final String HH_MM = "([01][0-9]|2[0-3]):[0-5][0-9]";
    record Input(@Min(1) @Max(7) int weekday, @NotNull @Pattern(regexp = HH_MM) String startsAt,
                 @NotNull @Pattern(regexp = HH_MM) String endsAt) {}

    private final AvailabilityService availability;

    AvailabilityController(AvailabilityService availability) { this.availability = availability; }

    @GetMapping
    List<WeeklyInterval.View> list(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID dentist) {
        return availability.list(user.clinicId(), dentist);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    WeeklyInterval.View add(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID dentist,
                            @Valid @RequestBody Input slot) {
        return availability.add(user.clinicId(), dentist, slot.weekday(),
                LocalTime.parse(slot.startsAt()), LocalTime.parse(slot.endsAt()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID dentist, @PathVariable UUID id) {
        availability.remove(user.clinicId(), dentist, id);
    }
}
