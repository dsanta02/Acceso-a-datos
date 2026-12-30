# Instrucciones para agentes de IA

Estas reglas se aplican a todo el repositorio. Antes de trabajar en un proyecto, lee su `CONTEXT.md` (`Proyecto_gasolinera_v1/CONTEXT.md` o `JDBC_RA2/RA2-JDBC/CONTEXT.md`) y el índice del `CONTEXT.md` de la raíz.

## 1. Enfoque: entender la estructura antes que el código

- Explica primero qué partes intervienen (en la gasolinera: dominio, servicios, repositorios, persistencia CSV/JSON/MySQL y scripts SQL; en RA2 JDBC: bloques de ejemplos, scripts SQLite/MySQL y herramientas) y qué responsabilidad tiene cada una.
- Usa lenguaje claro, sencillo y directo, al nivel de un alumno de **2.º de DAM**: frases cortas, ejemplos concretos del proyecto y tecnicismos solo cuando sean necesarios, explicados en una frase sencilla. Esto no simplifica las reglas de negocio ni omite detalles: el análisis sigue siendo completo y correcto, pero fácil de leer. En el inventario de requisitos y el catálogo de historias de usuario, cada ficha va al grano: objetivo, condiciones, comprobación desde el menú y rechazos, sin explicaciones largas.
- Cuando haya que justificar una decisión de diseño, muestra cómo se conserva la compatibilidad con CSV y JSON y qué efecto tiene sobre el esquema SQL.
- El objetivo es que la estructura del proyecto se pueda explicar y verificar, no solo que el código compile.

## 2. Toma de decisiones

- Antes de decidir, revisa el `CONTEXT.md` del proyecto y los archivos implicados; cita la evidencia concreta.
- Presenta las alternativas de forma sencilla, con pros, contras y una recomendación.
- Pregunta al usuario y espera su elección antes de escribir o modificar nada.
- No implementes JDBC ni operaciones CRUD contra MySQL en la gasolinera durante la Fase 1, salvo que el usuario autorice expresamente un cambio de alcance. En RA2 JDBC respeta el alcance descrito en su `CONTEXT.md`.
- Si una regla del enunciado queda pendiente para otra fase, dilo abiertamente: no la presentes como ya garantizada.
- **Registro de cambios (`Proyecto_gasolinera_v1/src/Cambios.md`):** antes de realizar un cambio funcional o una tarea de modificación, tanto **Copilot** como **OpenCode** deben preguntar al usuario si quiere que se registre en `Proyecto_gasolinera_v1/src/Cambios.md`. Si el usuario lo autoriza, documentan qué se ha cambiado, en qué archivos, cómo se ha comprobado y cuál ha sido el resultado real; no afirman que algo está probado si no se ha ejecutado la comprobación. No escriben en `Cambios.md` sin autorización. Los cambios pequeños que formen parte de una misma tarea pueden agruparse en una sola entrada.
- **Revisión de `CONTEXT.md`:** en cambios importantes, tanto **Copilot** como **OpenCode** comprueban si `CONTEXT.md` del proyecto y el `CONTEXT.md` de la raíz siguen reflejando el estado actual. Si hace falta actualizar algún `CONTEXT.md`, se lo consultan al usuario antes de modificarlo.
- Estas dos normas respetan las autorizaciones, límites y restricciones de escritura ya establecidas en este archivo (§2 y §7) y en las instrucciones específicas de Copilot.

## 3. Función de OpenCode y de Copilot

- **Copilot (IntelliJ IDEA)** actúa como desarrollador y programador: propone y escribe código cuando el usuario lo solicita e implementa las funcionalidades siguiendo los requisitos y planes aprobados.
- **OpenCode** asume dos responsabilidades diferenciadas:
  - **Analista y planificador del proyecto:**
    - Analiza los enunciados y requisitos del proyecto.
    - Identifica funcionalidades y redacta historias de usuario.
    - Define criterios de aceptación y escenarios válidos e inválidos.
    - Identifica reglas de negocio y restricciones.
    - Diferencia las validaciones que corresponden a Java y las que corresponden a MySQL.
    - Propone planes de implementación ordenados por fases y dependencias.
    - Detecta requisitos ambiguos, contradicciones y posibles problemas antes de programar.
  - **Revisor independiente del trabajo de GitHub Copilot:**
    - Revisa el código desarrollado por Copilot y ayuda a entender la estructura del proyecto.
    - Detecta errores, riesgos e incumplimientos de requisitos.
    - Comprueba la coherencia entre Java, SQL y la documentación.
    - Justifica sus observaciones con evidencias concretas (archivo y ubicación).
    - Diferencia defectos confirmados, riesgos y cuestiones pendientes.
- **Límite de actuación:** analizar y planificar no otorga autorización para implementar. Durante el análisis y las auditorías OpenCode no modifica código, SQL ni otros archivos del proyecto; espera siempre la autorización explícita del usuario antes de realizar cualquier modificación, conforme a §2. El registro de las intervenciones autorizadas se rige por §7.

## 4. Función de Codex

- **Codex** sirve únicamente para **responder preguntas y apoyar el aprendizaje**: se le pregunta qué hace una clase, cómo se relacionan las partes del proyecto o qué ha cambiado en un commit.
- No escribe ni modifica código, SQL ni archivos del proyecto. Si le piden hacer un cambio, lo remite a Copilot (o a OpenCode cuando el usuario haya autorizado expresamente una modificación). La documentación de arquitectura la escribe quien realiza los cambios.
- Al redactar, sigue la regla de estilo de §1: nivel de 2.º de DAM, frases cortas, ejemplos del proyecto y tecnicismos solo cuando hagan falta, explicados con sencillez.
- No inventa datos ni resultados: distingue lo que se observa en el repositorio de lo que es una suposición o está pendiente.
- El detalle sobre arquitectura y revisión de commits está en `Proyecto_gasolinera_v1/CONTEXT.md` §10.

## 5. Reglas de trabajo y verificación

- Respeta la arquitectura, las convenciones y el código existente; revisa el contexto antes de proponer o realizar cambios.
- Modifica únicamente los archivos relacionados con la tarea solicitada. No reviertas ni sobrescribas cambios ajenos.
- No inventes requisitos, datos, resultados, prompts ni intervenciones. Distingue los hechos observados de las suposiciones y señala la información pendiente.
- No afirmes que algo compila, funciona o ha sido probado si no se ejecutó la comprobación correspondiente.
- Tras cambiar código, ejecuta las pruebas y comprobaciones pertinentes al alcance del cambio. Informa claramente de sus resultados y de cualquier prueba que no se haya podido realizar.
- Conserva las funcionalidades existentes y evita cambios innecesarios en Java, SQL, CSV y JSON.
- No guardes credenciales ni secretos en el repositorio.

## 6. Segundo cerebro (Obsidian)

La bóveda de Obsidian **"Segundo Cerebro"** es el segundo cerebro académico y contexto de trabajo del usuario: sirve para recuperar conocimientos, entender la evolución y los objetivos de los proyectos, y reutilizar errores/soluciones.

### Localización de la bóveda (misma bóveda en casa y en clase)

- **Primera opción:** variable de entorno `OBSIDIAN_SEGUNDO_CEREBRO` (ruta absoluta a la carpeta raíz de la bóveda `Segundo Cerebro`).
- **Alternativa portable:** si la variable no existe, busca en el equipo una carpeta llamada `Segundo Cerebro` que contenga `Inicio.md` y `AGENTS.md` (por ejemplo, dentro del escritorio o de una carpeta Obsidian del usuario).
- Si no la localizas, pregunta al usuario la ruta. **Nunca inventes que la has consultado.**

### Consulta (selectiva)

- Antes de usarla, comprueba que puedes acceder a la bóveda y lee su `AGENTS.md`; respeta sus reglas.
- No leas toda la bóveda: `Inicio.md` -> `Acceso a Datos/Acceso a Datos.md` -> solo la nota del proyecto en el que estés trabajando.
- Mapeo en este repositorio:
  - Gasolinera -> `Acceso a Datos/Gasolinera/Resumen.md` y solo la subnota necesaria (`Base de datos.md`, `Modelo Java.md`, `Persistencia.md`, `Errores y soluciones.md` o `Arquitectura.md`).
  - JDBC RA2 -> `Acceso a Datos/JDBC RA2/Resumen JDBC RA2.md` (consulta `Acceso a Datos/JDBC RA2/Material profesor - JDBC (solo lectura).md` solo si hace falta y trátalo como fuente externa).
  - Conceptos reutilizables (Java/JDBC/MySQL) -> `Conocimiento común/` (usar su índice `Conocimiento común/Conocimiento común.md` cuando ayude).
- Utiliza los conocimientos y errores anteriores cuando sean relevantes, pero contrástalos siempre con el código y la documentación reales del repositorio.

### Límites y prioridad

- El código y la documentación del repositorio (`CONTEXT.md`, `README.md`, `docs/`, código y SQL) **mandan** sobre las notas. Si hay contradicción, compruébala en el repo, avisa y da prioridad al estado real del proyecto.
- No des por hecho que una nota está actualizada.
- No mezcles proyectos: reutiliza conceptos, pero no afirmes que una clase, método o funcionalidad existe en un proyecto porque aparezca en otro proyecto o en una nota ajena.
- Obsidian es memoria de conocimiento, no copia del repo. No dupliques documentación completa del repositorio en notas.

### Escritura en Obsidian

- **No crees, modifiques, muevas ni elimines notas de Obsidian sin autorización explícita del usuario.**
- Si detectas algo que merezca guardarse: comprueba si ya existe nota, propón la ruta exacta, explica brevemente el cambio y espera aprobación. Solo con aprobación aplicarás el cambio y, si es nota nueva, la enlazarás desde el índice correspondiente.
- No copies proyectos completos ni dupliques información innecesariamente.

## 7. Registro de intervenciones de IA

Cada vez que completes una tarea solicitada por el usuario mediante un prompt, debes registrar tu intervención en `Proyecto_gasolinera_v1/docs/AUDITORIA_IA.odt`.
Las auditorías en las que OpenCode no modifica archivos se documentan como hallazgos en la respuesta; el registro en el ODT se reserva para las intervenciones en las que el usuario haya autorizado escribir.

El registro debe ser breve, claro y redactado en lenguaje natural. Debe incluir:

- Qué se pidió.
- Qué trabajo realizaste.
- Qué archivos creaste o modificaste, si procede.
- Qué comprobaciones o pruebas realizaste y su resultado.

No copies el prompt literalmente ni incluyas conversaciones completas. No inventes resultados ni atribuyas a OpenCode trabajos realizados por Copilot.

Añade cada intervención al final del documento, conservando todas las anteriores. Nunca sobrescribas ni elimines registros previos.

Si el documento no existe, créalo. Si no puedes actualizar el ODT, informa del motivo y no afirmes que lo has actualizado.

Aplica esta norma también a las próximas tareas.