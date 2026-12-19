package mx.nexbook.dental.identity;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class IdentityController {
    private final IdentityService identity;

    IdentityController(IdentityService identity) { this.identity = identity; }

    record Registration(@NotBlank @Size(max = 120) String clinicName,
                        @NotNull @Valid Credentials credentials) {}
    record SessionView(String clinicName, String email, String role) {}
    record Token(String token) {}

    @GetMapping("/csrf")
    Token csrf(CsrfToken token) { return new Token(token.getToken()); }

    @PostMapping("/clinics")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody Registration input) {
        identity.register(input.clinicName(), input.credentials());
    }

    @GetMapping("/session")
    SessionView session(@AuthenticationPrincipal ClinicUser user) {
        String role = user.getAuthorities().iterator().next().getAuthority().substring(5);
        return new SessionView(identity.clinicName(user.clinicId()), user.getUsername(), role);
    }

    @GetMapping("/members")
    List<IdentityService.Member> members(@AuthenticationPrincipal ClinicUser user) {
        return identity.members(user.clinicId());
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    void add(@AuthenticationPrincipal ClinicUser user, @Valid @RequestBody Credentials input) {
        identity.addReceptionist(user.clinicId(), input);
    }
}
