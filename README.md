# NEXBOOK Dental

![Java 21](https://img.shields.io/badge/Java-21-b45309?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-REST-247144?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-31648c?logo=postgresql&logoColor=white)
![React y TypeScript](https://img.shields.io/badge/React-TypeScript-2166a5?logo=react&logoColor=white)
[![GitHub Actions](https://github.com/ChristopherQB/nexbook-dental/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/ChristopherQB/nexbook-dental/actions/workflows/ci.yml)

NEXBOOK Dental organiza la atención de un consultorio desde la primera cita hasta el cobro. Recepción registra pacientes y administra la agenda. Odontología documenta la atención y prepara planes de tratamiento. Administración supervisa el equipo, el catálogo, el inventario y los ingresos.

Proyecto personal de portafolio y aprendizaje de backend con Java y Spring Boot. La aplicación se ejecuta localmente con datos ficticios y admite varios consultorios en una sola instalación.

*NEXBOOK Dental is a multi-tenant dental practice management application built with Java, Spring Boot, PostgreSQL, and React. It covers scheduling, clinical records, treatment plans, and billing.*

[Arranque local](#arranque-local) · [Arquitectura](#arquitectura) · [Pruebas](#pruebas-y-verificación) · [Historial de cambios](CHANGELOG.md)

## Qué puedes hacer

| Área | Funciones disponibles |
|---|---|
| Consultorios y equipo | Registro de consultorios, inicio y cierre de sesión, roles de administración, recepción y odontología. |
| Pacientes y agenda | Directorio con búsqueda y paginación, odontólogos y horarios semanales, reservas y cancelaciones por fecha. |
| Expediente y odontograma | Notas con autor y fecha, piezas permanentes y temporales con numeración FDI e historial de cambios por pieza. |
| Servicios y tratamiento | Catálogo en MXN con baja lógica. Planes por paciente que conservan el nombre y precio de cada servicio al agregarse. |
| Presupuestos y pagos | Emisión de presupuestos, abonos, cálculo de adeudos, reporte financiero acumulado y presupuesto imprimible con opción de guardar como PDF. |
| Inventario y laboratorios | Entradas y salidas con motivo, pedidos y seguimiento desde la solicitud hasta la entrega, avisos internos de existencias y pedidos. |
| Auditoría y respaldos | Historial administrativo de escrituras exitosas autenticadas y scripts PowerShell para respaldar y restaurar la demo en una base separada. |

## Capturas

Estas pantallas corresponden a la demo local con datos ficticios.

| Agenda diaria | Directorio de pacientes |
|---|---|
| ![Agenda con una cita ficticia](docs/capturas/agenda.png) | ![Directorio con tres pacientes ficticios](docs/capturas/pacientes.png) |

## Arquitectura

El backend es un monolito modular. React y la API REST comparten el mismo origen. Los módulos de identidad, pacientes, odontólogos, agenda, clínica, catálogo, operación y auditoría comparten PostgreSQL. Flyway aplica las migraciones versionadas.

```mermaid
flowchart LR
    UI["React · TypeScript · Tailwind"] --> API["Spring MVC · API REST"]
    API --> Auth["Spring Security · sesión y roles"]
    API --> Modules["Módulos de negocio"]
    Modules --> DB[("PostgreSQL")]
    Auth --> DB
    Flyway["Flyway · migraciones"] --> DB
```

- **Aislamiento por consultorio.** El servidor toma el consultorio de la sesión y lo usa para filtrar las consultas. Las relaciones compuestas de pacientes, profesionales y citas refuerzan ese límite en la base de datos.
- **Reservas concurrentes.** La transacción bloquea al odontólogo y al paciente, comprueba disponibilidad y cruces y guarda la cita. La prueba de concurrencia comprueba que una solicitud obtiene `201` y la otra `409`.
- **Precios y abonos.** Las partidas conservan el precio pactado y PostgreSQL calcula el saldo con valores decimales. Una referencia de pago permite repetir una solicitud y evita duplicar el abono.
- **Acceso clínico.** Un odontólogo activo puede consultar expedientes de su consultorio. La baja revoca el acceso y conserva la autoría histórica. La API valida permisos y protección CSRF.
- **Auditoría.** V10 registra cuenta, fecha, método, plantilla de ruta y estado de escrituras autenticadas exitosas. El alcance y los resultados están en el [registro de verificación](docs/verificacion.md).

## Arranque local

Requisitos para esta opción. Docker Engine y Docker Compose.

1. Copia `.env.example` a `.env` y asigna una contraseña local a `DB_PASSWORD`.
2. Desde la raíz del repositorio ejecuta:

```sh
docker compose up --build -d
```

3. Abre la [aplicación local](http://127.0.0.1:8080/) y elige **Registrar un consultorio**. Usa un correo ficticio y una contraseña propia de al menos 12 caracteres.
4. Registra un paciente y un odontólogo ficticios. Define la disponibilidad del profesional en **Ver horarios** y reserva una cita para un día habilitado.
5. Para recorrer el flujo clínico, registra un servicio en administración, vincula una cuenta de odontología desde **Equipo del consultorio** y entra con ella. Desde el expediente, registra una nota o crea un plan. Vuelve a administración y abre **Presupuestos y cobros** para emitirlo y registrar un abono.

La aplicación usa el puerto `8080`. Si ya está ocupado, puedes definir `APP_PORT=8081` en `.env`. `docker compose down` detiene el entorno y conserva el volumen de PostgreSQL.

### Comprobar el arranque con Docker Compose

Desde la raíz del repositorio, ejecuta `docker compose ps`. Comprueba que `db` indique `healthy` y que `app` esté en ejecución. La aplicación puede tardar unos segundos más en responder mientras Spring Boot arranca y Flyway aplica las migraciones.

Abre [la página inicial](http://127.0.0.1:8080/) y comprueba que aparezca la pantalla de acceso. Después abre [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html) o consulta la [especificación OpenAPI](http://127.0.0.1:8080/v3/api-docs) para comprobar que el backend responde. Si configuraste otro `APP_PORT`, usa ese puerto en ambas comprobaciones.

Si la página sigue sin abrir, revisa primero los mensajes de Spring Boot. Si el contenedor de la base de datos tampoco aparece como saludable, revisa su salida.

```sh
docker compose logs --tail 50 app
docker compose logs --tail 50 db
```

[Swagger UI local](http://127.0.0.1:8080/swagger-ui/index.html) · [Especificación OpenAPI local](http://127.0.0.1:8080/v3/api-docs) · [Migraciones](src/main/resources/db/migration)

<details>
<summary>Arranque y respaldo con PostgreSQL nativo en Windows</summary>

Necesitas Java 21, Maven 3.9 o superior, Node 22.12 o superior y los binarios de PostgreSQL 18.

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build
mvn -DskipTests package
.\scripts\demo-local.ps1
```

La demo crea su clúster en `.local/demo`. Para respaldarlo y restaurar una copia en otra base del mismo clúster:

```powershell
$archivo = .\scripts\respaldo-demo.ps1
$baseRestaurada = .\scripts\respaldo-demo.ps1 -RestoreFrom $archivo
```

</details>

## Pruebas y verificación

```sh
mvn -B verify
```

JUnit y Mockito cubren la lógica del backend. Las pruebas de integración levantan PostgreSQL 18 con Testcontainers y ejercitan la API por HTTP. La [ejecución de V10](https://github.com/ChristopherQB/nexbook-dental/actions/runs/50576027238) pasó las **16 pruebas**, levantó la aplicación con Compose y comprobó por HTTP la página inicial y la API.

[Decisión de arquitectura](docs/ADR-001.md) · [Guía educativa](docs/aprendizaje.md) · [Historias y siguientes entregas](docs/continuidad.md) · [Registro de verificación](docs/verificacion.md)
