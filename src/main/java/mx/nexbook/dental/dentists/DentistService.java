package mx.nexbook.dental.dentists;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class DentistService {
    private final DentistRepository dentists;

    DentistService(DentistRepository dentists) { this.dentists = dentists; }

    @Transactional(readOnly = true)
    public List<DentistView> directory(UUID clinicId, boolean includeInactive) {
        return dentists.directory(clinicId, includeInactive).stream().map(Dentist::view).toList();
    }

    @Transactional
    public DentistView register(UUID clinicId, String name) {
        return dentists.save(new Dentist(clinicId, name)).view();
    }

    @Transactional
    public void deactivate(UUID clinicId, UUID id) {
        if (dentists.deactivate(clinicId, id) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
