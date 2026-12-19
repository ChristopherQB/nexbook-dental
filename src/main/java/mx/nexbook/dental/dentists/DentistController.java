package mx.nexbook.dental.dentists;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import mx.nexbook.dental.identity.ClinicUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dentists")
class DentistController {
    record Registration(@NotBlank @Size(max = 120) String name) {}
    private final DentistService dentists;

    DentistController(DentistService dentists) { this.dentists = dentists; }

    @GetMapping
    List<DentistView> directory(@AuthenticationPrincipal ClinicUser user) {
        return dentists.directory(user.clinicId(), user.isAdministrator());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    DentistView register(@AuthenticationPrincipal ClinicUser user, @Valid @RequestBody Registration input) {
        return dentists.register(user.clinicId(), input.name());
    }

    @PutMapping("/{id}/inactive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(@AuthenticationPrincipal ClinicUser user, @PathVariable UUID id) {
        dentists.deactivate(user.clinicId(), id);
    }
}
