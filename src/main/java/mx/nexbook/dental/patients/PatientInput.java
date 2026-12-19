package mx.nexbook.dental.patients;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

record PatientInput(@NotBlank @Size(max = 120) String name,
                    @Size(max = 25) String phone,
                    @PositiveOrZero Long version) {}
