# Registro de verificación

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
