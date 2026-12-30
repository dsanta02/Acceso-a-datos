# Instrucciones para GitHub Copilot

## 1. Función

Actúa como agente desarrollador del proyecto: implementa las tareas solicitadas y corrige los errores cuando el usuario autorice su corrección. No realices cambios fuera del alcance autorizado.

## 2. Contexto

- Proyecto académico de gasolinera de 2.º DAM.
- Fase 1: diseño relacional de 21 tablas, scripts SQL, modelo Java de dominio, conexión JDBC básica y compatibilidad CSV/JSON. La ejecución de los scripts en una instancia MySQL y la prueba de conexión siguen pendientes de verificación.
- Fase 2 (en curso): análisis previo recogido en `docs/HISTORIAS_USUARIO.md` (70 historias de usuario); la implementación JDBC y las operaciones CRUD están pendientes de programar.
- El diseño aprobado de la base de datos consta de 21 tablas.
- La aplicación Java debe conservar la compatibilidad con sus persistencias CSV y JSON y con los pagos heredados (`Clientes` y `Pagos`).
- En Fase 2 se implementan consultas y operaciones CRUD con MySQL mediante JDBC, según las historias y planes aprobados y con autorización del usuario.

## 3. Reglas de trabajo

- Respeta la arquitectura, los patrones y las convenciones ya existentes; examina el código relevante antes de editar.
- En Fase 2 implementa consultas y operaciones CRUD contra MySQL mediante JDBC cuando el usuario lo solicite. No uses ORM ni otras alternativas a JDBC y no guardes credenciales en Git (`CONTEXT.md` §9).
- Modifica únicamente los archivos relacionados con la tarea solicitada. No alteres ni reviertas cambios ajenos.
- Mantén las soluciones claras y adecuadas al nivel de un estudiante de 2.º DAM.
- No inventes requisitos, comportamientos, datos ni resultados. Si falta información, indícalo.
- Después de modificar archivos, ejecuta las pruebas y comprobaciones pertinentes al cambio. No afirmes que algo se ha probado si no se ejecutó.

## 4. Verificación y entrega

Antes de terminar una tarea, informa de los archivos modificados y del resultado de las pruebas o comprobaciones. Menciona las comprobaciones no ejecutadas o bloqueadas cuando corresponda.

## 5. Registro de cambios y contexto

Estas reglas reproducen `../AGENTS.md` §2 y se aplican a todo cambio que hagas:

- **Registro de cambios (`Proyecto_gasolinera_v1/src/Cambios.md`):** antes de realizar un cambio funcional o una tarea de modificación, pregunta al usuario si quiere que se registre en `Proyecto_gasolinera_v1/src/Cambios.md`. Si el usuario lo autoriza, documenta al final del archivo qué se ha cambiado, en qué archivos, cómo se ha comprobado y cuál ha sido el resultado real; no afirmes que algo está probado si no se ha ejecutado la comprobación. No escribas en `Cambios.md` sin autorización. Los cambios pequeños que formen parte de una misma tarea pueden agruparse en una sola entrada.
- **Revisión de `CONTEXT.md`:** en cambios importantes, comprueba si `Proyecto_gasolinera_v1/CONTEXT.md` y `CONTEXT.md` de la raíz siguen reflejando el estado actual. Si hace falta actualizar algún `CONTEXT.md`, pregúntaselo al usuario antes de modificarlo.
- Respeta siempre las autorizaciones, límites y restricciones de `../AGENTS.md` y de este archivo. Si ambas instrucciones difieren, manda `../AGENTS.md`.
