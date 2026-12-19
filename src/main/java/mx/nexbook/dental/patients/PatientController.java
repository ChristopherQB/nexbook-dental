package mx.nexbook.dental.patients;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/patients")
class PatientController {
    private final PatientService patients;

    PatientController(PatientService patients) { this.patients = patients; }

    @GetMapping
    PatientService.Directory search(@AuthenticationPrincipal ClinicUser user,
            @RequestParam(defaultValue = "") @Size(max = 120) String q,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page) {
        return patients.search(user.clinicId(), q, page);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PatientView create(@AuthenticationPrincipal ClinicUser user, @Valid @RequestBody PatientInput input) {
        return patients.create(user.clinicId(), input);
    }

    @PutMapping("/{id}")
    PatientView edit(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID id,
                     @Valid @RequestBody PatientInput input) {
        return patients.edit(user.clinicId(), id, input);
    }
}
