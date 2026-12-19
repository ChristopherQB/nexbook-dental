# Recorrido educativo · Registrar y editar un paciente

## Cómo se conserva el historial de una pieza

Desde **Expedientes**, abre un paciente, entra en **Odontograma** y selecciona una pieza. **Sin registro** indica que todavía no se guardó una observación. **Sin hallazgo** es un estado que un profesional registró expresamente.

`OdontogramController` valida el código de pieza, el estado, la longitud del detalle y la revisión anterior. `OdontogramService.current` selecciona la revisión más reciente de cada pieza. `history` devuelve revisiones de una sola pieza en páginas de 15. Los tres métodos reutilizan la autorización clínica del expediente.

Para comprender `append`, abre la misma pieza en dos pestañas. Guarda en la primera y después intenta guardar en la segunda. La consulta exige que la revisión enviada coincida con la última. La clave primaria de V6 impide que dos transacciones confirmen el mismo número de revisión. Ante un conflicto, la interfaz conserva el texto del formulario mientras revisas el historial. El caso se reproduce con `mvn "-Dtest=ClinicFlowTest#odontogramKeepsEachToothHistoryAndRejectsStaleOrForeignWrites" test`.

| Operación | Ruta bajo /api/clinical/patients/{patient}/odontogram | Resultado |
|---|---|---|
| GET | Raíz | Estado más reciente de las piezas con registros |
| GET | /{tooth}?page=0 | Historial por pieza |
| POST | /{tooth} | Nueva revisión con finding, detail y previousRevision |

**Objetivo.** Poder explicar, reproducir y verificar la regla «una cuenta sólo accede a los pacientes de su consultorio». Empieza con un consultorio y una cuenta ficticios creados desde la aplicación. Reproduce el flujo en una rama de estudio. Utiliza la prueba de acceso entre consultorios como criterio de finalización.

## Del formulario a la tabla

1. En `frontend/src/patients.tsx`, `PatientForm.save` recoge nombre y teléfono. Al editar añade la versión que recibió al abrir el formulario. `Patients` muestra la página del directorio, la búsqueda y el formulario. Su efecto ignora respuestas de búsquedas anteriores cuando cambia la consulta.
2. En `frontend/src/api.ts`, `api` obtiene un token llamando a `GET /api/csrf`. Envía el token en una cabecera para la escritura. El navegador conserva la cookie de sesión de ese origen. Los componentes reciben una respuesta tipada o un error que pueden mostrar.
3. `SecurityConfig.security` establece qué rutas son públicas, cuáles requieren un usuario autenticado y cuáles requieren administración. Spring Security valida sesión y CSRF antes de llamar al controlador. `passwords` registra el codificador de contraseñas utilizado en el alta y en la verificación de las credenciales.
4. `PatientController.create` recibe el usuario autenticado y un `PatientInput`. Extrae el consultorio de `ClinicUser.clinicId()`. `PatientController.search` recibe búsqueda y página. `edit` recibe además el identificador del paciente en la ruta. El contrato de salida `PatientView` expone identificador, nombre, teléfono, fecha y versión.
5. `PatientService.create` construye un `Patient` y ejecuta `saveAndFlush` para materializar la escritura y obtener la versión generada. El constructor asigna UUID, consultorio y fecha. `Patient.update` recorta los campos y transforma el teléfono ausente en cadena vacía. `view` convierte la entidad en una respuesta.
6. `PatientService.search` usa un `PageRequest` y ordena por fecha e identificador. `PatientRepository.findByClinicIdAndNameContainingIgnoreCase` expresa el filtro compuesto que Spring Data convierte en consulta. El servicio devuelve un `Directory` con las filas y la información de paginación.
7. `PatientService.edit` busca por identificador **y** consultorio con `findByIdAndClinicId`. Si encuentra la fila, compara la versión del cliente. Una versión distinta devuelve 409. Hibernate también comprueba la versión al escribir. Así se cubren dos peticiones que hubieran leído la misma versión antes de que se confirmara la primera.

## Cómo se obtiene el consultorio

`DentalApplication.main` inicia Spring. `IdentityController.register` recibe un nombre y un `Credentials` validado. `IdentityService.register` guarda una entidad `Clinic` e invoca `createAccount` para guardar `Account` con la contraseña codificada y el rol ADMIN. `normalize` aplica la misma normalización de correo al alta y al acceso. `ClinicRepository.save` guarda el consultorio y `findById` permite recuperar su nombre para el panel. `AccountRepository.saveAndFlush` comprueba la restricción única de correo durante la transacción. Un duplicado devuelve 409 y la transacción revierte el alta completa.

Al iniciar sesión, el filtro de formulario llama a `loadUserByUsername`. El servicio usa `AccountRepository.findByEmail` y `Account.principal` construye un `ClinicUser` que extiende el usuario de Spring Security. Su autoridad distingue ADMIN y RECEPTION. `session` compone la respuesta `SessionView` con el nombre que obtiene `clinicName`. El método `csrf` expone el token. Los métodos `members` y `add` gestionan el equipo. El primero usa `findByClinicIdOrderByEmail` y devuelve correo y rol. El segundo llama a `addReceptionist`, que establece el rol y toma el consultorio de la sesión. Los DTO de salida impiden serializar la contraseña codificada.

## Anotaciones utilizadas en este flujo

| Anotación | Qué cambia en NEXBOOK Dental |
|---|---|
| @SpringBootApplication | Inicia la autoconfiguración y el descubrimiento de componentes desde el paquete raíz. |
| @Configuration, @Bean | Registran la cadena de filtros y el codificador disponibles para inyección. |
| @RestController, @RequestMapping | Publican métodos HTTP bajo /api o /api/patients y serializan las respuestas. |
| @GetMapping, @PostMapping, @PutMapping | Asocian la operación de lectura, alta o edición con la ruta correspondiente. |
| @RequestBody, @PathVariable, @RequestParam | Extraen respectivamente el JSON, el identificador en la ruta y los parámetros de búsqueda. |
| @AuthenticationPrincipal | Entrega el usuario de la sesión autenticada al controlador. |
| @Valid, @NotNull, @NotBlank, @Size, @Email | Activan validación y comprueban presencia, contenido, longitud y formato antes del servicio. |
| @Min, @Max, @PositiveOrZero | Acotan la página solicitada y rechazan versiones negativas. |
| @ResponseStatus | Fija 201 al crear una fila o cuenta correctamente. |
| @Service, @Transactional | Registran la lógica de aplicación y delimitan la unidad de trabajo que se confirma o revierte. |
| @Entity, @Table, @Id | Mapean entidades, la tabla clinic_account y las claves primarias. |
| @Version | Hibernate incluye la versión en la escritura para detectar cambios concurrentes. |
| @Override | El compilador comprueba que loadUserByUsername implementa el contrato de autenticación. |

Los constructores inyectan las dependencias explícitas. Los constructores vacíos protegidos permiten que JPA hidrate entidades desde filas. Los `record` de entrada y salida agrupan datos inmutables del contrato HTTP.

## Dependencias y decisiones que puedes verificar

- **Web MVC y Validation** convierten JSON en DTO y rechazan un nombre vacío con 400.
- **Security** gestiona los filtros, las sesiones, la autorización, el codificador y la protección CSRF. El navegador puede obtener un nuevo token tras el cambio de sesión. [Referencia de Spring Security](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)
- **Spring Data JPA y el controlador JDBC PostgreSQL** persisten entidades y ejecutan consultas derivadas. La migración SQL y el módulo PostgreSQL de **Flyway** crean y versionan el esquema antes de que Hibernate lo valide.
- **springdoc-openapi** describe los controladores y sirve Swagger UI. [Documentación de springdoc](https://springdoc.org/)
- **React, React DOM y TypeScript** renderizan los formularios, mantienen el estado y declaran las formas de las respuestas. **Vite** empaqueta el cliente y **Tailwind CSS** proporciona la base y utilidades de estilos.
- **JUnit, Mockito, AssertJ y Spring Boot Test** ejecutan casos, sustituyen el repositorio en la prueba unitaria, expresan las aserciones y levantan el servidor de las pruebas HTTP. **Testcontainers PostgreSQL** proporciona la base efímera del flujo predeterminado. Maven resuelve y empaqueta estas piezas. Docker Compose conecta los servicios y GitHub Actions declara el flujo de verificación del repositorio.

## Reproducción por el estudiante

1. Lee la migración V1 y dibuja las dos relaciones de consultorio. Señala qué columna impide guardar un paciente sin dueño. Predice qué ocurre si registras dos veces el mismo correo en dos consultorios.
2. Implementa la lectura del directorio en tu rama desde entidad hasta controlador. Registra dos consultorios ficticios, da de alta un paciente en el primero y predice la respuesta para cada sesión. Ejecuta `mvn "-Dtest=ClinicFlowTest#patientDirectoryIsIsolatedAndRejectsStaleEdits" test` con Docker o con la base dedicada de pruebas.
3. Abre la misma ficha en dos pestañas, edita el teléfono en una y guarda otro valor desde la segunda. Explica qué representa el 409 y verifica qué valor quedó almacenado al volver al directorio.
4. Traza en el código qué impide a recepción agregar otra cuenta. Ejecuta la prueba de permisos. Anota el comando, resultado observado, explicación propia y dudas en la PR de tu rama educativa.

## Siguiente recorrido · Dar de baja a un odontólogo

`Dentist` crea una ficha activa con UUID propio y el identificador del consultorio. Su método `view` entrega un `DentistView` con los tres campos que necesita React. El controlador recibe el nombre en `Registration` y valida su longitud y contenido. Al listar, `ClinicUser.isAdministrator` consulta la autoridad de la sesión. Así `DentistController.directory` decide si incluye a los profesionales inactivos.

`DentistService.register` guarda la nueva entidad dentro de una transacción. `directory` transforma filas en DTO. En `DentistRepository.directory`, la anotación `@Query` expresa en JPQL el filtro de consultorio y estado. `deactivate` actualiza la fila mediante un único UPDATE condicionado a UUID y consultorio. `@Modifying` indica a Spring Data que la consulta modifica filas. El servicio traduce cero filas afectadas a 404. Repetir la baja sobre la misma ficha permite que un cliente reintente una petición cuya respuesta perdió.

En la interfaz, `Dentists.refresh` vuelve a leer el directorio, `register` envía el nombre y `deactivate` solicita la baja después de confirmarla. El usuario puede cancelar antes de enviar la petición. La cadena de seguridad de Spring aplica el permiso aunque alguien llame al endpoint directamente.

Para reproducir la funcionalidad, abre una sesión de administración y otra de recepción. Predice el contenido de cada lista tras la baja y compruébalo. Localiza la condición del UPDATE que distingue una ficha ajena. Ejecuta `mvn "-Dtest=ClinicFlowTest#dentistDirectoryRetainsIdentityAndEnforcesClinicAndRoleScope" test` y explica por qué una sesión recibe 403 y otra 404.

## Del horario semanal a la cita

`AvailabilityController` valida día y horas. `AvailabilityService.add` bloquea la fila del odontólogo activo mediante `@Lock(PESSIMISTIC_WRITE)` y comprueba el cruce con `WeeklyIntervalRepository.overlaps`. Una franja que termina a las 10:00 permite otra que empieza a las 10:00. Al quitarla, `remove` exige el mismo profesional y consultorio. La entidad `WeeklyInterval` sólo guarda el profesional, el día y las horas. El consultorio se obtiene de la relación con el profesional.

`AgendaController.book` obtiene los identificadores y la fecha del DTO. `AgendaService.book` comprueba fecha local y disponibilidad. `requireBookingWindow` exige la transacción del llamador mediante `Propagation.MANDATORY`. Así conserva el bloqueo del profesional hasta confirmar o revertir la cita. Luego bloquea al paciente, busca cruces de ambos e inserta. La migración exige que ambos pertenezcan al consultorio de la cita incluso si se intenta guardar una referencia incorrecta. `JdbcClient` permite expresar las consultas con parámetros y usar la misma transacción de Spring que JPA.

`day` reúne nombres y horarios de una fecha. `cancel` conserva la fila y marca el estado que la excluye de la búsqueda de cruces. En React, `Agenda` obtiene la fecha inicial en la zona del consultorio. `Day` presenta la lista y confirma cancelaciones. `Booking` consulta pacientes y disponibilidad para construir el DTO.

Prueba dos reservas que compartan paciente y tengan profesionales distintos. Averigua por qué bloquear únicamente al profesional sería insuficiente. Ejecuta `mvn "-Dtest=ClinicFlowTest#competingBookingsProtectBothDentistAndPatient" test` y comprueba qué petición recibe 409.
