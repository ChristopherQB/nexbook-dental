package mx.nexbook.dental.dentists;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface DentistRepository extends Repository<Dentist, UUID> {
    boolean existsByIdAndClinicIdAndActiveTrue(UUID id, UUID clinicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Dentist d where d.clinicId = :clinic and d.id = :dentist and d.active = true")
    Optional<Dentist> lockActive(UUID clinic, UUID dentist);

    Dentist save(Dentist dentist);

    @Query("""
            select d from Dentist d where d.clinicId = :clinicId
            and (:includeInactive = true or d.active = true)
            order by d.active desc, lower(d.name), d.id
            """)
    List<Dentist> directory(UUID clinicId, boolean includeInactive);

    @Modifying
    @Query("update Dentist d set d.active = false where d.id = :id and d.clinicId = :clinicId")
    int deactivate(UUID clinicId, UUID id);
}
