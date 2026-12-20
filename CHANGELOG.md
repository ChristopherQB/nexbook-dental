# Historial de cambios

## Operación y auditoría

- Planes de tratamiento, presupuestos imprimibles, abonos, saldos, inventario y pedidos de laboratorio.
- Avisos internos y reporte financiero por consultorio.
- Auditoría de escrituras autenticadas con acceso administrativo y paginación.

## Catálogo de servicios por consultorio

- Registro, edición y baja lógica con precio en MXN y control de versión. Administración gestiona el catálogo. Recepción y los odontólogos activos consultan los servicios vigentes.

## En desarrollo · Odontograma por pieza

- Selección de piezas permanentes y temporales desde el expediente clínico. El mapa muestra el último estado registrado y permite consultar las revisiones anteriores con su autor.
- Migración V6 y control de concurrencia por paciente y pieza. Una actualización sobre una revisión desactualizada devuelve 409.

## En desarrollo · Expediente clínico

- Vinculación de una cuenta a un odontólogo activo y consulta de todos los expedientes de su consultorio.
- Historial paginado de notas con autor y fecha del servidor. La baja del profesional conserva la autoría y bloquea sus nuevas consultas y escrituras.

## En desarrollo · Operación diaria

- Agenda inicial por fecha, alta y cancelación de citas y disponibilidad semanal por profesional.
- Migraciones V3 y V4 para zona horaria, horarios y citas con referencias dentro del mismo consultorio.
- Pruebas HTTP con reservas concurrentes. Respaldo y restauración de la demo nativa en una base nueva.

## En desarrollo · NB-005 · Directorio de odontólogos

- Alta administrativa, consulta por rol y baja lógica con conservación del identificador.
- Migración V2, interfaz React y prueba HTTP de permisos, aislamiento y baja repetida.

## En desarrollo · Primera entrega local · 2026-12-18

- Alta transaccional de consultorios y administradores, inicio y cierre de sesión y cuentas de recepción.
- Directorio de pacientes con alta, búsqueda paginada y edición con control de versión.
- Migración inicial para PostgreSQL, API documentada con OpenAPI y cliente React en español.
- Pruebas HTTP con PostgreSQL y prueba unitaria del servicio. Definición de CI y construcción multietapa para Compose.
- Guía de aprendizaje, decisión de arquitectura, backlog de los 20 módulos y registro de verificaciones.

Este corte es local. Consulta el [registro de verificación](docs/verificacion.md) para conocer el estado del arranque en contenedores.
