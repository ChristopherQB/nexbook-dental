package mx.nexbook.dental.clinical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class TreatmentController {
    record Item(@NotNull UUID serviceId, @NotNull @PositiveOrZero Long version, @Min(1) @Max(999) int quantity) {}
    record Input(@NotBlank @Size(max = 120) String title, @NotEmpty @Size(max = 100) List<@NotNull @Valid Item> lines) {}
    record Created(UUID id) {}
    record Amount(@NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal amount) {}
    private final TreatmentService plans;
    TreatmentController(TreatmentService plans) {
        this.plans = plans;
    }

    @GetMapping("/clinical/patients/{patient}/plans")
    List<TreatmentService.Summary> history(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient) {
        return plans.history(user, patient);
    }

    @PostMapping("/clinical/patients/{patient}/plans")
    @ResponseStatus(HttpStatus.CREATED)
    Created create(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient, @Valid @RequestBody Input input) {
        return new Created(plans.create(user, patient, input));
    }

    @GetMapping("/budgets")
    List<TreatmentService.Summary> budgets(@AuthenticationPrincipal ClinicUser user) {
        return plans.list(user.clinicId());
    }

    @GetMapping("/clinical/patients/{patient}/plans/{id}")
    TreatmentService.Detail clinicalDetail(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient, @PathVariable UUID id) {
        return plans.clinicalDetail(user, patient, id);
    }

    @GetMapping("/budgets/{id}")
    TreatmentService.Detail detail(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID id) {
        return plans.detail(user.clinicId(), id);
    }

    @PutMapping("/budgets/{id}/issued")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void issue(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID id) {
        plans.quote(user.clinicId(), id);
    }

    @PutMapping("/budgets/{id}/payments/{reference}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void pay(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID id, @PathVariable UUID reference, @Valid @RequestBody Amount input) {
        plans.pay(user.clinicId(), id, reference, input.amount());
    }
}
