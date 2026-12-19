package mx.nexbook.dental.identity;

import java.util.List;
import java.util.UUID;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public final class ClinicUser extends User {
    private final UUID clinicId;
    private final UUID dentistId;

    ClinicUser(UUID clinicId, UUID dentistId, String email, String hash, String role) {
        super(email, hash, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        this.clinicId = clinicId;
        this.dentistId = dentistId;
    }

    public UUID clinicId() { return clinicId; }
    public UUID dentistId() { return dentistId; }

    public boolean isAdministrator() {
        return getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
