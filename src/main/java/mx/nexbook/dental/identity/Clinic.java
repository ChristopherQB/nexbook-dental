package mx.nexbook.dental.identity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

@Entity
class Clinic {
    @Id
    private UUID id;
    private String name;
    private String timeZone = "America/Mexico_City";

    protected Clinic() {}

    Clinic(String name) {
        this.id = UUID.randomUUID();
        this.name = name.strip();
    }

    UUID id() { return id; }
    String name() { return name; }
    String timeZone() { return timeZone; }
}
