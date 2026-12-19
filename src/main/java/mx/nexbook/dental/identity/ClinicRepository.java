package mx.nexbook.dental.identity;

import java.util.UUID;
import org.springframework.data.repository.Repository;

interface ClinicRepository extends Repository<Clinic, UUID> {
    Clinic save(Clinic clinic);
    java.util.Optional<Clinic> findById(UUID id);
}
