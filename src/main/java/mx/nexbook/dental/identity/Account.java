package mx.nexbook.dental.identity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "clinic_account")
class Account {
    @Id
    private UUID id;
    private UUID clinicId;
    private UUID dentistId;
    private String email;
    private String passwordHash;
    private String role;

    protected Account() {}

    Account(UUID clinicId, UUID dentistId, String email, String passwordHash, String role) {
        this.id = UUID.randomUUID();
        this.clinicId = clinicId;
        this.dentistId = dentistId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    ClinicUser principal() { return new ClinicUser(id, clinicId, dentistId, email, passwordHash, role); }
    UUID dentistId() { return dentistId; }
    String email() { return email; }
    String role() { return role; }
}
