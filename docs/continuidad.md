# Plan de entregas y punto de reanudación

## Primera entrega · Directorio por consultorio

| Ticket local | Historia | Aceptación |
|---|---|---|
| NB-001 | Como titular quiero registrar mi consultorio y acceder a él. | El registro crea consultorio y administrador en la misma transacción. Las credenciales abren una sesión y el cierre revoca el acceso. |
| NB-002 | Como administrador quiero incorporar a recepción. | Puedo crear una cuenta de recepción y ver mi equipo. Recepción recibe 403 al administrar cuentas. |
| NB-003 | Como recepcionista quiero localizar y actualizar pacientes. | Puedo registrar nombre y teléfono opcional, buscar por nombre, paginar y editar. Otro consultorio carece de acceso incluso con el UUID del paciente. Una edición obsoleta devuelve 409. |
| NB-004 | Como evaluador quiero reproducir la entrega. | Compilar cliente y servidor, ejecutar pruebas y abrir la aplicación desde Compose. La validación del arranque con Docker en este equipo sigue abierta. |

## Secuencia de los 20 módulos

| Entrega | Módulos del alcance original | Resultado esperado |
|---|---|---|
| 1 · Directorio | 2 consultorios, 3 autenticación y autorización, 4 usuarios y permisos, 5 pacientes | Primera porción implementada. Alta de clínica, roles administración/recepción y directorio por clínica. |
| 2 · Operación diaria | 6 odontólogos, 7 agenda y disponibilidad, 1 panel principal | Alta de odontólogo, horarios y citas sin traslapes, panel con la agenda del día. |
| 3 · Atención | 8 expedientes clínicos, 9 odontograma interactivo, 10 catálogo de servicios, 11 planes de tratamiento | Relacionar paciente, piezas, servicios y plan dentro del consultorio. |
| 4 · Cobros | 12 presupuestos, 13 pagos, abonos y adeudos, 16 documentos PDF | Emitir presupuesto, registrar abono y consultar saldo reproducible. |
| 5 · Recursos | 14 inventario, 15 laboratorios, 17 notificaciones | Movimientos de existencias, seguimiento de pedidos y avisos internos sin proveedor de pago. |
| 6 · Administración | 18 reportes, 19 auditoría, 20 respaldos y restauración | Conciliar cifras, consultar trazabilidad de cambios y verificar una restauración con datos ficticios. |

## Implementado y verificado localmente · NB-005

**Historia.** Como administrador quiero dar de alta odontólogos en mi consultorio para asignarles citas en la siguiente historia.

**Alcance.** Registrar nombre visible, estado activo y consultorio. Una cuenta de acceso y una ficha de odontólogo representan conceptos independientes. Recepción lista profesionales activos. Administración registra y desactiva.

**Aceptación propuesta.** Crear dos consultorios. Registrar un odontólogo en el primero. Comprobar que nadie del segundo pueda leerlo o desactivarlo. Comprobar que desactivarlo conserve su identidad para las citas históricas. Entregar migración V2, API, interfaz mínima y prueba de aislamiento.

**Impacto acordado para la implementación.** La migración V2 añade una tabla independiente de odontólogos con UUID, consultorio, nombre y estado. Las filas existentes de pacientes y cuentas conservan su contrato. El alta y la baja lógica quedan reservadas a administración. La lista de administración incluye inactivos y la de recepción sólo activos. Dos fichas pueden compartir nombre y se distinguen por UUID. La baja se expresa con PUT a un subrecurso de inactividad y se puede repetir. Ningún formulario de este ticket crea credenciales. El directorio se incorpora a la navegación de ambos roles.

La verificación de Compose de NB-004 sigue abierta. Las historias son tickets locales listos para trasladar al repositorio remoto.

## NB-006 · Disponibilidad semanal

**Historia.** Como administrador quiero definir los horarios de atención de cada odontólogo para que recepción pueda consultar cuándo atiende.

**Criterios propuestos.** Los intervalos se asocian al consultorio, odontólogo y día de la semana. La hora de inicio precede a la de fin. Dos intervalos de un mismo profesional pueden tocarse en sus extremos. Un solapamiento debe rechazarse incluso ante escrituras concurrentes. Recepción consulta horarios de profesionales activos dentro de su clínica. Antes de implementar, documentar cómo se representará la zona horaria del consultorio.

La reserva de citas utilizará esa disponibilidad en una historia posterior.

**Decisión previa a V3.** Guardar en cada consultorio el identificador IANA de su zona horaria. Los consultorios nuevos y existentes empezarán con `America/Mexico_City`. Cada intervalo pertenece a un odontólogo, que determina su consultorio, y expresa día ISO (lunes = 1) y horas locales con precisión de minutos. Sólo se administran horarios de profesionales activos. Administración agrega y retira intervalos, recepción consulta. Antes de insertar, la transacción bloquea la fila del odontólogo y comprueba el solapamiento. Dos peticiones sobre el mismo profesional se procesan en orden. Pacientes y sesiones mantienen sus contratos previos y la sesión añade el campo timeZone.

## NB-007 · Agenda diaria y reservas

**Historia.** Administración y recepción necesitan reservar una cita para un paciente con un profesional activo y consultar la agenda del consultorio por fecha.

**Decisión previa a V4.** Interpretar la fecha y las horas en la zona del consultorio. Admitir sólo citas futuras, dentro de una franja semanal completa del odontólogo. El paciente y el odontólogo deben pertenecer al consultorio autenticado. Bloquear primero al odontólogo y después al paciente antes de comprobar cruces e insertar. Los extremos contiguos son válidos. Cancelar libera el horario y conserva la fila en la agenda. Un cambio de disponibilidad o la baja posterior de un profesional conserva las reservas ya creadas para que el equipo pueda consultarlas y cancelarlas. El panel inicial mostrará las citas del día con opción de cambiar la fecha.

## Dos líneas de trabajo

**Asistida.** Partir del último commit, elegir un ticket, describir criterios, diseñar el esquema y la API, implementar, probar, revisar el diff y actualizar el registro. Usar una rama por historia y una PR con evidencia. Etiquetar una release cuando pasen sus criterios.

**Educativa.** Crear una rama de estudio para reproducir el mismo flujo. Empezar por la lectura guiada del directorio. Hacer una predicción antes de ejecutar cada prueba y explicar qué capa garantiza la regla. Incorporar ayuda después del primer intento propio. El estudiante puede comparar su solución con el commit asistido.

## NB-008 · Respaldo local antes de actualizar la demo

Al pasar de V2 a V4, guardar un archivo PostgreSQL de formato personalizado bajo `.local/backups` y restaurarlo en una base nueva del clúster de demostración. La operación incluye todos los consultorios locales. Verificar el historial de Flyway y los recuentos de tablas sobre la copia. El respaldo se conserva fuera de Git y la restauración nunca sustituye la base activa. Esta entrega cubre la demo nativa de Windows.

## NB-009 · Acceso clínico y notas de expediente

Para iniciar el expediente clínico, vincular una cuenta de odontólogo con su ficha profesional dentro del consultorio. Definir el alcance de lectura y firma de notas, el acceso después de la baja y los permisos de recepción. El criterio inicial es que una cuenta de recepción pueda gestionar citas sin consultar contenido clínico y que una cuenta profesional de otra clínica no pueda abrir el expediente.

**Decisión del usuario antes de V5.** Un odontólogo activo puede abrir el expediente de cualquier paciente de su consultorio, incluso sin una cita asignada. Administración vincula una cuenta a una única ficha profesional. La cuenta clínica busca pacientes, lee notas y agrega entradas con autor y fecha fijados por el servidor. Recepción y administración carecen de acceso al contenido clínico en esta entrega. La baja profesional revoca el acceso clínico incluso desde sesiones ya abiertas. Corregir una nota exige agregar una nueva entrada. Los datos de demostración son ficticios.

## Cambios de requisitos

### NB-010 · Odontograma por pieza

Como odontólogo activo quiero seleccionar una pieza del paciente y registrar su estado, para que otro profesional de mi consultorio pueda consultar qué observé y cuándo. La primera versión abarca piezas permanentes y temporales con numeración FDI. Permite registrar una observación de la pieza completa. La ficha vacía significa «sin registro».

**Impacto previsto antes de V6.** Se añade una tabla de observaciones con pieza, estado, detalle, autor y revisión. Cada cambio crea una fila. Al enviar una versión desactualizada, la API responde 409 y el odontólogo puede revisar el cambio antes de volver a guardar. Se reutilizan los permisos de expediente y los vínculos de paciente y autor con su consultorio. Las notas clínicas existentes conservan su contrato. Las superficies individuales quedan para una ampliación.

La numeración se basa en el sistema de dos dígitos para identificar piezas. [ISO 3950](https://committee.iso.org/standard/68292.html?browse=tc)

### NB-011 · Catálogo de servicios

**Decisión previa a V7.** Administración crea servicios y edita nombre, precio y estado. Recepción y odontología activa consultan los servicios vigentes de su consultorio. El precio admite cero y hasta dos decimales en MXN. Una revisión por servicio evita sobrescribir cambios concurrentes. La baja conserva el identificador. Los futuros presupuestos guardarán el precio unitario acordado al agregar una partida.

Como administrador quiero registrar un servicio dental con nombre y precio en MXN para que el equipo lo pueda seleccionar al preparar un plan. Probar aislamiento entre consultorios, precisión de centavos, rechazo de precios negativos y baja lógica. Antes de relacionar servicios con presupuestos, definir cómo conservar el precio acordado si cambia el catálogo.

Antes de implementar un cambio, abrir una solicitud con motivo, comportamiento actual y propuesto, alternativas, impacto en permisos, datos existentes, API, interfaz y pruebas. Registrar la decisión y los criterios de aceptación. Una decisión arquitectónica nueva se documenta en otro ADR que mencione al anterior.

**Continuación · NB-012.** Preparar planes de tratamiento por paciente con partidas seleccionadas del catálogo. Al crear cada partida, conservar nombre, precio unitario en MXN y cantidad para poder reproducir el total después de una actualización del servicio.

**Decisión previa a V8.** Odontología crea el plan completo dentro del expediente con una o más partidas. Cada partida captura el precio vigente de un servicio activo del consultorio. Administración o recepción emite un presupuesto por plan y registra abonos positivos en MXN. Una referencia de pago permite reintentar el registro sin duplicar el importe. Las transacciones serializan los cobros de un mismo presupuesto y rechazan sobrepagos. El importe pendiente se calcula con las partidas y los pagos registrados.

**Decisión previa a V9.** Administración registra materiales en unidades enteras, entradas y salidas con motivo. El saldo debe permanecer entre cero y un millón de unidades. Los pedidos de laboratorio se identifican por proveedor y descripción ficticia, con estados solicitado, recibido y entregado. Recepción puede consultar existencias y registrar o dar seguimiento a pedidos dentro de su consultorio. El panel administrativo mostrará materiales agotados y pedidos recibidos pendientes de entrega.

**Auditoría general · V10.** Administración puede consultar las escrituras HTTP exitosas de usuarios autenticados desde Auditoría. Se registran fecha, cuenta, método, plantilla de ruta y estado. El listado se filtra por consultorio y se pagina por identificador. Se guardan exclusivamente metadatos. El registro ocurre tras completar la petición y los errores de almacenamiento quedan en el log de la aplicación. El historial comienza al instalar V10.
