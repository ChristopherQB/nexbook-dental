package mx.nexbook.dental.patients;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class PatientServiceTest {
    @Test
    void editingAnUnknownPatientNeverWrites() {
        var repository = mock(PatientRepository.class);
        UUID clinic = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndClinicId(id, clinic)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new PatientService(repository)
                .edit(clinic, id, new PatientInput("Demo", "", 0L)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
        verify(repository, never()).saveAndFlush(any());
    }
}
