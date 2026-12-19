package mx.nexbook.dental.dentists;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface DentistRepository extends Repository<Dentist, UUID> {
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
