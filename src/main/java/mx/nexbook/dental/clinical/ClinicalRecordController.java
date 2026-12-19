package mx.nexbook.dental.clinical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/clinical/patients/{patient}/notes")
class ClinicalRecordController {
    record Entry(@NotBlank @Size(max = 4000) String body) {}
    private final ClinicalRecordService records;

    ClinicalRecordController(ClinicalRecordService records) { this.records = records; }

    @GetMapping
    ClinicalRecordService.History history(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient,
                                         @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page) {
        return records.history(user, patient, page);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    void append(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient, @Valid @RequestBody Entry entry) {
        records.append(user, patient, entry.body());
    }
}
