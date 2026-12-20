# Registro de verificación

## Operación y auditoría

- V9 pasó 15 pruebas con PostgreSQL y el flujo de presupuesto, abono, saldo y PDF en Edge.
- V10 pasó 16 pruebas con PostgreSQL. La nueva prueba comprobó escrituras exitosas, plantillas de ruta sin identificadores de pacientes y acceso administrativo por consultorio. TypeScript y Vite compilaron el cliente.
- Docker Compose aceptó la configuración local. Docker Desktop agotó su tiempo de arranque. El workflow de GitHub ejecuta las pruebas con Testcontainers y comprueba el arranque de Compose por HTTP.

## Catálogo · NB-011

Maven completó 13 pruebas con PostgreSQL local, sin fallos, errores u omisiones. Se comprobaron aislamiento, permisos, precisión de centavos, precio cero, entradas inválidas, baja lógica y conflicto por versión. TypeScript y Vite compilaron el cliente. Después de respaldar la demo e instalar V7, se registró «Consulta de demostración» desde Edge y se verificó su precio de 125.05 MXN tras recargar.

## Odontograma por pieza · 19 de diciembre de 2026

- TypeScript y Vite compilaron el cliente. Maven completó `clean verify` contra PostgreSQL local con 12 pruebas, 0 fallos, 0 errores y 0 omitidas. La nueva prueba verificó revisiones concurrentes, conservación de observaciones, piezas inválidas, permisos y aislamiento entre consultorios.
- El primer respaldo falló porque la instancia de PostgreSQL de la demo estaba detenida. Se inició ese clúster, se repitió el respaldo y se restauró en una base de ensayo independiente.
- En Edge a 390 píxeles se verificaron 32 botones de dentición permanente, 20 de temporal, registro de observaciones y lectura tras recargar. La segunda pestaña recibió un conflicto al guardar una edición obsoleta. Tras revisar la nueva observación pudo guardar su propia revisión.
- El mismo JAR se instaló en la demo. Flyway aplicó V6 y la cuenta profesional consultó el odontograma de su paciente ficticio con HTTP 200.

## Expediente clínico · 19 de diciembre de 2026

- La primera compilación detectó dos parámetros de lambda llamados `auth` en la configuración de seguridad. Se renombró el parámetro interno y se repitió la compilación desde cero.
- TypeScript y Vite compilaron la interfaz. Maven completó `clean verify` con PostgreSQL local. Se ejecutaron 11 pruebas, sin fallos, errores ni omisiones. El caso clínico cubrió lectura entre dos odontólogos del mismo consultorio, autoría asignada por el servidor, acceso denegado a recepción y administración, aislamiento entre consultorios y revocación de sesiones clínicas tras la baja.
- Se respaldó la demo V4 y se restauró en una base separada. En Edge a 390 píxeles se vinculó una cuenta profesional, se abrió el expediente de un paciente sin cita, se guardó una nota ficticia y se comprobó su autor tras recargar.
- Se instaló el mismo JAR en el puerto 8080. Flyway aplicó V5 a la demo. Se verificaron por HTTP el acceso administrativo, el acceso profesional y la lectura del historial ficticio con el rol DENTIST. Las claves de demostración se mantienen fuera del repositorio.

## Primera entrega · 18 de diciembre de 2026

| Comprobación | Resultado observado |
|---|---|
| TypeScript y Vite · npm run build | Compilación de producción completada. CSS y JavaScript incluidos en el JAR. |
| Maven · clean verify con Java 21 y PostgreSQL 18.6 dedicado | 6 pruebas ejecutadas, 0 fallos, 0 errores, 0 omitidas. Cinco recorridos HTTP y una prueba con Mockito. |
| Flyway y JPA | V1 aplicada sobre un esquema vacío y validación de Hibernate completada al arrancar. |
| Edge, prueba de extremo a extremo | Registro de consultorio, alta, edición y búsqueda de paciente, alta de recepción, cierre de sesión e ingreso con el segundo rol completados. Directorio comprobado a 390 píxeles de ancho. |
| Compose · docker compose config --quiet | Código de salida 0. Arranque con el motor Docker y ejecución mediante Testcontainers pendientes. |
| GitHub Actions | Workflow creado. Ejecución remota pendiente de disponer de un repositorio remoto. |

## Incidencias reales

- **Docker Desktop.** El inicio agotó el tiempo de espera. El diagnóstico indicó un fallo al acceder al socket local dockerInference. La alternativa fue un clúster PostgreSQL exclusivo en loopback y la misma suite de pruebas HTTP. Compose y Testcontainers requieren otra verificación cuando el motor Docker responda.
- **Compilación del cliente.** Node recibió EPERM al resolver el directorio del usuario dentro del sandbox. La compilación terminó correctamente en el entorno local autorizado.
- **Arranque nativo de la demo.** Al redirigir la salida, el inicio de PostgreSQL retenía la tubería y retrasaba la ejecución de Java. El lanzador espera únicamente al proceso pg_ctl mediante su identificador de proceso. Se verificó el arranque del JAR y el acceso por HTTP.
- **Prueba en navegador.** El primer guion intentó rellenar el correo antes de que terminara el cierre de sesión. Se esperó a que apareciera el encabezado de acceso antes de rellenarlo. El recorrido completo pasó después del cambio.

La captura del README proviene de la aplicación ejecutada en Edge con tres pacientes ficticios.

## Directorio de odontólogos · NB-005

- Maven completó `clean verify` con Java 21 y PostgreSQL 18.6 dedicado. Se ejecutaron 7 pruebas, con 0 fallos, 0 errores y 0 omitidas.
- Flyway aplicó V2 sobre la base con V1 existente. El nuevo recorrido HTTP verificó que otro consultorio recibe 404 al intentar la baja y que recepción recibe 403 al intentar registrar o desactivar. La baja repetida devolvió 204, conservó el UUID y ocultó el registro en recepción.
- TypeScript y Vite compilaron la interfaz. En Edge se verificaron dos sesiones, alta, consulta, cancelación y confirmación de baja. En un ancho de 390 píxeles se verificaron el listado de recepción y la ausencia de desplazamiento horizontal de la página.
- La demo nativa arrancó con el JAR actualizado en 127.0.0.1:8080. La verificación de Compose y Testcontainers sigue pendiente porque el motor Docker local continúa sin responder.

## Operación diaria · NB-006 a NB-008

- Maven completó `clean verify` en una copia de compilación limpia, con PostgreSQL 18.6. Se ejecutaron 10 pruebas con 0 fallos, 0 errores y 0 omitidas. El cliente compiló con TypeScript y Vite.
- Dos sesiones enviaron escrituras en paralelo. En los tres casos (horarios cruzados, citas cruzadas para un odontólogo y citas cruzadas para un paciente) se obtuvo una creación y un 409. La suite también comprobó intervalos contiguos, cancelación y nueva reserva, aislamiento y permisos.
- El respaldo de la demo V2 se restauró en una base independiente. Coincidieron la versión y los recuentos de 7 consultorios, 12 cuentas, 7 pacientes y 1 odontólogo. Flyway aplicó después V3 y V4 a la demo y se verificó el acceso con la cuenta administrativa.
- En Edge a 390 píxeles se completaron alta de paciente y profesional, definición de horario, búsqueda, reserva y cancelación. El primer guion buscaba el selector por coincidencia exacta de etiqueta. Se corrigió para localizar el combobox por rol y nombre accesible y el recorrido pasó.
