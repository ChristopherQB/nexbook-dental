package mx.nexbook.dental.patients;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
class Patient {
    @Id
    private UUID id;
    private UUID clinicId;
    private String name;
    private String phone;
    private Instant createdAt;
    @Version
    private Long version;

    protected Patient() {}

    Patient(UUID clinicId, PatientInput input) {
        this.id = UUID.randomUUID();
        this.clinicId = clinicId;
        this.createdAt = Instant.now();
        update(input);
    }

    void update(PatientInput input) {
        this.name = input.name().strip();
        this.phone = input.phone() == null ? "" : input.phone().strip();
    }

    PatientView view() { return new PatientView(id, name, phone, createdAt, version); }
}
