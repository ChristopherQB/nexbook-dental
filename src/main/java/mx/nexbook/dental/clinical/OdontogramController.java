package mx.nexbook.dental.clinical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/clinical/patients/{patient}/odontogram")
class OdontogramController {
    private static final String TOOTH = "[1-4][1-8]|[5-8][1-5]";
    private static final int MAX_PREVIOUS_REVISION = Integer.MAX_VALUE - 1;
    private static final int MAX_HISTORY_PAGE = 1_000_000;

    record Entry(@NotNull OdontogramService.Finding finding, @NotNull @Size(max = 1000) String detail,
                 @NotNull @Min(0) @Max(MAX_PREVIOUS_REVISION) Integer previousRevision) {}

    private final OdontogramService odontogram;

    OdontogramController(OdontogramService odontogram) { this.odontogram = odontogram; }

    @GetMapping
    List<OdontogramService.Observation> current(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient) {
        return odontogram.current(user, patient);
    }

    @GetMapping("/{tooth}")
    OdontogramService.History history(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient,
            @PathVariable @Pattern(regexp = TOOTH) String tooth,
            @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_HISTORY_PAGE) int page) {
        return odontogram.history(user, patient, tooth, page);
    }

    @PostMapping("/{tooth}")
    @ResponseStatus(HttpStatus.CREATED)
    void append(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID patient,
            @PathVariable @Pattern(regexp = TOOTH) String tooth, @Valid @RequestBody Entry entry) {
        odontogram.append(user, patient, tooth, entry.finding(), entry.detail(), entry.previousRevision());
    }
}
