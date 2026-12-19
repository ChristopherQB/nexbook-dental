package mx.nexbook.dental.dentists;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

@Entity
class Dentist {
    @Id
    private UUID id;
    private UUID clinicId;
    private String name;
    private boolean active;

    protected Dentist() {}

    Dentist(UUID clinicId, String name) {
        this.id = UUID.randomUUID();
        this.clinicId = clinicId;
        this.name = name.strip();
        this.active = true;
    }

    DentistView view() { return new DentistView(id, name, active); }
}
