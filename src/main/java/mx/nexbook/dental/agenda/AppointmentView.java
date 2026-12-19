package mx.nexbook.dental.agenda;

import java.time.LocalDate;
import java.util.UUID;

record AppointmentView(UUID id, LocalDate date, String startsAt, String endsAt,
                       String dentistName, String patientName, boolean cancelled) {}
