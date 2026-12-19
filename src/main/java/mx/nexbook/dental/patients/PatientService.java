package mx.nexbook.dental.patients;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class PatientService {
    private final PatientRepository patients;

    PatientService(PatientRepository patients) { this.patients = patients; }

    record Directory(List<PatientView> items, long total, int pages) {}

    @Transactional(readOnly = true)
    public Directory search(UUID clinicId, String query, int page) {
        var order = Sort.by(Sort.Direction.DESC, "createdAt", "id");
        var results = patients.findByClinicIdAndNameContainingIgnoreCase(clinicId, query.strip(),
                PageRequest.of(page, 15, order));
        return new Directory(results.map(Patient::view).getContent(), results.getTotalElements(),
                results.getTotalPages());
    }

    @Transactional
    public PatientView create(UUID clinicId, PatientInput input) {
        return patients.saveAndFlush(new Patient(clinicId, input)).view();
    }

    @Transactional
    public PatientView edit(UUID clinicId, UUID id, PatientInput input) {
        Patient patient = patients.findByIdAndClinicId(id, clinicId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!Objects.equals(patient.view().version(), input.version())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Actualiza la ficha antes de editar");
        }
        patient.update(input);
        try {
            return patients.saveAndFlush(patient).view();
        } catch (OptimisticLockingFailureException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La ficha cambió", ex);
        }
    }
}
