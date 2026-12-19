# NEXBOOK Dental

Proyecto personal de portafolio para aprender Java 21 y Spring Boot construyendo un sistema multi-tenant de gestión dental. La primera entrega permite a dos consultorios registrar y actualizar pacientes de forma independiente. Se ejecuta localmente y utiliza exclusivamente datos ficticios.

La pantalla inicial presenta la agenda del día. Administración define horarios semanales de atención. Administración y recepción pueden reservar y cancelar citas. El servidor comprueba la disponibilidad y evita cruces por profesional y por paciente.

![Directorio del consultorio con tres pacientes ficticios](docs/directorio.png)

## Probar la aplicación

1. Con Docker Engine y Compose disponibles, copia `.env.example` a `.env` en la raíz. Define `DB_PASSWORD` con una contraseña local aleatoria. En el equipo de desarrollo ya se generó ese archivo.
2. Ejecuta el siguiente comando desde la raíz del repositorio.

```sh
docker compose up --build -d
```

3. Abre [NEXBOOK Dental](http://127.0.0.1:8080). Selecciona **Registrar un consultorio**, escribe un nombre ficticio, un correo como `administracion@example.test` y una contraseña propia de al menos 12 caracteres.
4. Registra un paciente ficticio y búscalo por nombre. Desde **Equipo del consultorio**, crea una cuenta de recepción y entra con ella en una ventana privada.
5. En otra sesión, registra un segundo consultorio y comprueba que su directorio empieza vacío.
6. Desde **Odontólogos**, registra un profesional ficticio como administrador. En recepción aparece en la lista de activos. Confirma su baja en administración y vuelve a abrir el directorio en recepción para comprobar el cambio.
7. Sobre un odontólogo activo, abre **Ver horarios** y agrega un intervalo semanal. En **Agenda diaria**, selecciona una fecha futura que coincida con ese día, reserva una cita para un paciente y confirma que aparezca como programada. Al cancelarla queda registrada como cancelada.

El cliente y la API comparten el puerto 8080. Si la demo nativa ya ocupa ese puerto, configura `APP_PORT=8081` en `.env` y abre el puerto 8081. La primera compilación descarga imágenes y dependencias. `docker compose down` detiene los servicios y conserva el volumen. La base de datos queda dentro de la red de Compose. Consulta los resultados observados en el [registro de verificación](docs/verificacion.md).

## Alternativa probada en Windows

Requiere Java 21 y los binarios de PostgreSQL 18. Si ya existe `target/dental-0.1.0-SNAPSHOT.jar` en esta copia de trabajo, ejecuta directamente el último comando. Para compilar desde una copia limpia, usa también Node 22.12 o superior y Maven 3.9 o superior. PowerShell distingue `npm.cmd` del script `npm.ps1`.

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build
mvn -DskipTests package
.\scripts\demo-local.ps1
```

El script crea un clúster exclusivo en `.local/demo`, genera una clave aleatoria y escucha en 127.0.0.1. Usa el puerto 55484 para PostgreSQL y el 8080 para la aplicación. Puedes indicar `-AppPort 8081` o `-PostgresBin 'C:\otra\ruta\bin'`. Detén Java con Ctrl+C en su terminal y usa `.\scripts\demo-local.ps1 -StopDatabase` para apagar esa base. El volumen Docker y el clúster nativo conservan sus datos por separado.

## Backend y contrato HTTP

Spring Boot organiza el código en los módulos [identity](src/main/java/mx/nexbook/dental/identity) y [patients](src/main/java/mx/nexbook/dental/patients). Spring Security autentica sesiones, los servicios delimitan transacciones y Spring Data JPA consulta PostgreSQL. Flyway mantiene el [esquema](src/main/resources/db/migration/V1__clinics_accounts_patients.sql). El directorio muestra 15 pacientes por página, con los más recientes primero.

| Método y ruta | Quién | Resultado |
|---|---|---|
| GET /api/csrf | Cualquier sesión | Token para la cabecera X-CSRF-TOKEN |
| POST /api/clinics | Visitante | Crea consultorio y administrador. JSON con clinicName y credentials, que contiene email y password |
| POST /api/login | Visitante | Recibe email y password como formulario URL-encoded y abre sesión |
| GET /api/session | Usuario autenticado | Consultorio, correo y rol |
| POST /api/logout | Usuario autenticado | Cierra sesión |
| GET, POST /api/members | Administración | Lista el equipo o crea una cuenta de recepción |
| GET /api/patients?q=&page=0 | Administración y recepción | Lista paginada con items, total y pages |
| POST /api/patients | Administración y recepción | Registra name y phone opcional |
| PUT /api/patients/{id} | Administración y recepción | Actualiza con name, phone y la última version recibida |
| GET /api/dentists | Administración y recepción | Lista profesionales del consultorio. Recepción ve sólo activos. |
| POST /api/dentists | Administración | Registra un odontólogo activo a partir de su nombre (name). |
| PUT /api/dentists/{id}/inactive | Administración | Da de baja al profesional y conserva su UUID. Repetir la operación devuelve 204. |
| GET /api/dentists/{id}/availability | Administración y recepción | Intervalos semanales del profesional activo en hora local del consultorio. |
| POST /api/dentists/{id}/availability | Administración | Agrega weekday (lunes = 1), startsAt y endsAt (HH:mm). Un cruce devuelve 409. |
| DELETE /api/dentists/{id}/availability/{intervalId} | Administración | Retira el horario semanal. Las citas existentes se conservan. |
| GET /api/appointments?date=AAAA-MM-DD | Administración y recepción | Agenda de una fecha, incluidos los registros cancelados. |
| POST /api/appointments | Administración y recepción | Recibe dentistId, patientId, date, startsAt y endsAt. Devuelve el UUID de la cita. |
| PUT /api/appointments/{id}/cancelled | Administración y recepción | Cancela la cita y libera el horario para una nueva reserva. |
| POST /api/dentists/{id}/account | Administración | Vincula un correo y una contraseña a la ficha de un profesional activo. |
| GET /api/clinical/patients/{id}/notes?page=0 | Odontólogo activo | Consulta las notas de cualquier paciente de su consultorio, ordenadas de la más reciente a la más antigua. |
| POST /api/clinical/patients/{id}/notes | Odontólogo activo | Agrega una nota de hasta 4000 caracteres. El servidor asigna autor y fecha. |

Para probar el expediente, registra un paciente y un odontólogo ficticios. En **Equipo del consultorio**, crea una cuenta con el rol **Odontología** y vincúlala a su ficha. Inicia sesión con esa cuenta, busca al paciente en **Expedientes**, abre su historial y agrega una nota. El paciente puede carecer de citas previas. Una segunda cuenta clínica activa del mismo consultorio puede leer la nota con su autor original. La baja del autor conserva sus notas y revoca su acceso.

El módulo [dentists](src/main/java/mx/nexbook/dental/dentists) mantiene las fichas profesionales. La [migración V2](src/main/resources/db/migration/V2__dentist_directory.sql) incorpora su tabla e índice de consulta al esquema inicial.

Las operaciones de escritura requieren cookie de sesión y token CSRF. El directorio obtiene el identificador de consultorio del usuario autenticado. Swagger UI permite consultar los controladores y sus modelos. Los filtros de inicio y cierre de sesión están descritos en la tabla anterior. [Swagger UI local](http://127.0.0.1:8080/swagger-ui/index.html) · [OpenAPI JSON](http://127.0.0.1:8080/v3/api-docs)

## Pruebas y desarrollo

```sh
mvn verify
```

Por defecto, la suite inicia PostgreSQL 18 con Testcontainers y usa HTTP real para probar registro, autenticación, CSRF, permisos, aislamiento de consultorios, control de versiones y publicación de OpenAPI. La prueba unitaria usa Mockito para verificar que una edición fuera de alcance no escribe. Con Docker detenido se puede ejecutar la misma suite sobre una base PostgreSQL de prueba dedicada y vacía, configurando `NEXBOOK_TEST_DB_URL`, `NEXBOOK_TEST_DB_USER` y `NEXBOOK_TEST_DB_PASSWORD`. La suite aplica migraciones y crea registros ficticios. El flujo de CI configura Java 21, ejecuta Maven, construye Compose y consulta la página y la API.

Para desarrollo interactivo del cliente, inicia el backend en 8080, ejecuta `npm --prefix frontend run dev` y abre la URL que indique Vite. El proxy envía las solicitudes de `/api` al backend.

## Aprendizaje y continuidad

### Respaldar y restaurar la demo nativa

Con el PostgreSQL de demostración en ejecución, usa PowerShell desde la raíz. El archivo contiene todos los datos ficticios y las cuentas del clúster de demo de la aplicación. Se guarda bajo `.local/backups`, fuera de Git. La restauración devuelve el nombre de una base nueva, independiente de la activa.

```powershell
$archivo = .\scripts\respaldo-demo.ps1
$baseRestaurada = .\scripts\respaldo-demo.ps1 -RestoreFrom $archivo
```

- [Guía educativa del primer flujo](docs/aprendizaje.md)
- [Historias, módulos y próximo ticket](docs/continuidad.md)
- [Decisión de arquitectura y modelo de aislamiento](docs/ADR-001.md)
- [Resultados e incidencias reproducibles](docs/verificacion.md)
- [Historial de cambios](CHANGELOG.md)

La demo utiliza software ejecutado en el equipo y carece de dependencias de pago obligatorio. El flujo de GitHub Actions está preparado para el futuro repositorio. El trabajo publicado debe describirse como proyecto personal de portafolio.
