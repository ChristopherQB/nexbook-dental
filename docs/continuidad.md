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

## Próximo ticket · NB-005

**Historia.** Como administrador quiero dar de alta odontólogos en mi consultorio para asignarles citas en la siguiente historia.

**Alcance propuesto.** Registrar nombre visible, estado activo y consultorio. Una cuenta de acceso y una ficha de odontólogo representan conceptos independientes. Recepción podrá listar profesionales activos. La administración podrá registrar y desactivar. Antes de programar, acordar qué campos y permisos necesita el flujo.

**Aceptación propuesta.** Crear dos consultorios. Registrar un odontólogo en el primero. Comprobar que nadie del segundo pueda leerlo o desactivarlo. Comprobar que desactivarlo conserve su identidad para las citas históricas. Entregar migración V2, API, interfaz mínima y prueba de aislamiento.

Antes de NB-005, cerrar la verificación de Compose de NB-004 y registrar su resultado en el historial. Las historias son tickets locales listos para trasladar al repositorio remoto.

## Dos líneas de trabajo

**Asistida.** Partir del último commit, elegir un ticket, describir criterios, diseñar el esquema y la API, implementar, probar, revisar el diff y actualizar el registro. Usar una rama por historia y una PR con evidencia. Etiquetar una release cuando pasen sus criterios.

**Educativa.** Crear una rama de estudio para reproducir el mismo flujo. Empezar por la lectura guiada del directorio. Hacer una predicción antes de ejecutar cada prueba y explicar qué capa garantiza la regla. Incorporar ayuda después del primer intento propio. El estudiante puede comparar su solución con el commit asistido.

## Cambios de requisitos

Antes de implementar un cambio, abrir una solicitud con motivo, comportamiento actual y propuesto, alternativas, impacto en permisos, datos existentes, API, interfaz y pruebas. Registrar la decisión y los criterios de aceptación. Una decisión arquitectónica nueva se documenta en otro ADR que mencione al anterior.
