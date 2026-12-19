package mx.nexbook.dental.patients;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

interface PatientRepository extends Repository<Patient, UUID> {
    Patient saveAndFlush(Patient patient);
    Optional<Patient> findByIdAndClinicId(UUID id, UUID clinicId);
    Page<Patient> findByClinicIdAndNameContainingIgnoreCase(UUID clinicId, String name, Pageable page);
}
