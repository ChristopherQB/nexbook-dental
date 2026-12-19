package mx.nexbook.dental.patients;

import java.time.Instant;
import java.util.UUID;

record PatientView(UUID id, String name, String phone, Instant createdAt, long version) {}
