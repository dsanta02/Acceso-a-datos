# Registro de cambios y mejoras del proyecto

Este archivo recoge la evolución del proyecto y distingue el trabajo disponible en el código de las tareas que todavía necesitan ejecutarse o verificarse. Las fechas se basan en el historial Git o en las comprobaciones registradas; cuando no existe evidencia, se indica como pendiente.

El documento se organiza en cuatro apartados: cambios del proyecto (§1), mejoras de la Fase 1 (§2), comprobaciones y pruebas (§3) y pendiente de realizar (§4).

## 1. Cambios del proyecto

### 2026-10-14 — Persistencia JSON y migración desde CSV

Se conserva el registro histórico asociado al commit `56da0227fd9c8a93a4fd6ba21beaa1b7c39972dd`:

- Se añadió `Jsons` para leer y guardar clientes y pagos en JSON.
- Se añadió `MigraCSVToJson` para migrar los datos existentes de CSV a JSON.
- Se adaptó `Main` para seleccionar/preparar el almacenamiento JSON y ofrecer la migración durante el inicio cuando correspondía.
- Se separó la migración de las operaciones ordinarias de la aplicación.
- Se mantuvieron los modelos y gestores existentes de clientes y pagos y la interfaz `ProcesosLeerEscribir` que se utilizaba entonces.
- El registro original también indicaba que la migración dejó de estar en el menú principal y se ofrece durante la preparación inicial del almacenamiento JSON.
- La lógica de inicio actual también contempla JSON existente que no se puede leer: solicita confirmación antes de reemplazarlo desde CSV y guarda una copia de seguridad.

Referencia conservada del registro anterior: [repositorio](https://github.com/dsanta02/Acceso-a-datos.git), commit `56da0227fd9c8a93a4fd6ba21beaa1b7c39972dd`.

### 2026-11-21 — Preparación de la arquitectura Java

El commit `56e32dc` registra la reorganización de la aplicación existente:

- Se incorporaron los contratos `ClienteRepository` y `PagoRepository` para desacoplar la gestión de las implementaciones concretas de almacenamiento.
- Se reorganizaron las capas de persistencia CSV y JSON, servicios, migración y aplicación de consola.
- Se actualizaron `Main`, `AplicacionConsola`, `GestionClientes` y `GestionPagos` para trabajar con las alternativas de almacenamiento existentes.
- Se añadió manejo explícito de errores de persistencia y se mantuvo la compatibilidad con los modelos heredados `Clientes` y `Pagos`.
- Se añadieron pruebas de integración para los flujos CSV/JSON y la migración.

La existencia de pruebas está confirmada en el proyecto; sus resultados concretos se indican únicamente en las comprobaciones ejecutadas que se registran más adelante.

### 2026-11-21 — Modelo de dominio Java para la ampliación

El commit `3aee398` registra la incorporación del modelo ampliado y sus pruebas:

- Se crearon entidades y tipos de dominio bajo `gasolinera.domain`, organizados por áreas funcionales: estaciones, personal, clientes, fidelización, catálogo, ventas, repostajes, campañas, incidencias, precios y tipos compartidos.
- Se implementaron, entre otras, las clases `Estacion`, `Empleado`, `Funcion`, `AsignacionFuncion`, `Cliente`, `Tarjeta`, `Producto`, `ProductoEnvasado`, `ProductoGranel`, `Venta`, `LineaVenta`, `PagoVenta`, `Devolucion` y `PagoRepostaje`.
- Se utilizaron referencias tipadas entre objetos y `BigDecimal` para valores monetarios y cantidades del nuevo dominio. Las modalidades de producto validan cantidades y calculan importes; la venta controla estados y pagos en memoria.
- Se añadieron `DominioDemo` y pruebas de dominio.
- Se mantuvieron `gasolinera.model.Clientes` y `gasolinera.model.Pagos` para que las persistencias CSV/JSON existentes no fueran sustituidas por las nuevas entidades.
- No se añadió JDBC ni persistencia MySQL desde Java.

### 2026-11-21 — Esquema relacional de 21 tablas y scripts SQL

Se añadieron los siguientes archivos:

- `sql/01_esquema.sql`: creación de la base `gasolinera` y las 21 tablas con claves, restricciones, tipos y acciones referenciales.
- `sql/02_triggers.sql`: trigger de historial de precios y triggers para reglas que no pudieron mantenerse como `CHECK` compatibles con MySQL 8.0.46.
- `sql/03_datos.sql`: datos ficticios relacionados para demostrar las entidades y asociaciones del caso.
- `sql/04_comprobaciones.sql`: consultas de revisión, prueba transaccional del historial y casos negativos comentados para ejecutarse por separado.

El esquema mantiene `PAGO_REPOSTAJE` separado de `PAGO_VENTA`. El pago de repostaje conserva un ID antiguo opcional, separado del ID técnico, y una precisión ampliada para litros. Los scripts incluyen escenarios de estaciones, personal y funciones, clientes y tarjetas, productos y proveedores, campañas, ventas, pagos, devoluciones, incidencias e historial de precios.

El trigger de producto registra solamente cambios reales de precio; al ser transaccional con InnoDB, su fila histórica debe revertirse junto con el cambio si se ejecuta `ROLLBACK`. Otros triggers protegen el historial frente a modificaciones y borrados ordinarios y conservan validaciones de negocio trasladadas desde `CHECK`.

Las correcciones de compatibilidad de MySQL 8.0.46 de este bloque están detalladas en §2 (`MF1-01` y `MF1-02`), junto con su estado de verificación.

### 2026-11-21 — Documentación del modelo

- Se creó `docs/MODELO_RELACIONAL.md`, que describe el esquema implementado, las 21 tablas, restricciones, relaciones y reglas que requieren lógica de aplicación o transacciones.
- Se creó `docs/JUSTIFICACION_MODELO_JAVA.md`, que explica las decisiones del dominio Java y distingue lo implementado de lo que todavía no está conectado a CSV/JSON o MySQL.

### 2026-11-22 — README de entrega

- Se creó `README.md` en la raíz con requisitos, orden de preparación de SQL, instrucciones para ejecutar la aplicación y las pruebas, estado de las reglas, operaciones JDBC futuras y pendientes de verificación.
- El README reemplaza la ubicación anterior `src/readme.md`; se conservó allí el contenido relevante sobre ejecución y persistencias al ampliarlo.
- Se actualizaron `AGENTS.md` e `.github/copilot-instructions.md` con instrucciones permanentes para agentes y el registro de IA. `docs/AUDITORIA_IA.odt` recoge intervenciones y señala como pendientes los datos de OpenCode que no tienen evidencia conservada.
- Se indicó expresamente que no se ha verificado la ejecución completa de los scripts contra un servidor MySQL.

### 2026-11-22 — Corrección del pago parcial de la venta 3

Registrada como mejora de la Fase 1 con identificador `MF1-03` en §2, donde se recogen el problema detectado, la modificación, los archivos afectados, la comprobación realizada y su estado de verificación.

### 2026-12-29 — Roles de agentes y catálogo de historias de Fase 2

Commit `aee2e43` («Documentar 70 historias de usuario de Fase 2 y registrar la intervencion»):

- Se creó `docs/HISTORIAS_USUARIO.md` con 70 historias (`HU-01` a `HU-70`), inventario de responsabilidades Java/MySQL, menú propuesto `M1`–`M11` + `0` y matriz de cobertura de las 10 reglas pendientes de `CONTEXT.md` §4. Todas las historias están marcadas como pendientes de implementar.
- Se añadió al final de `docs/AUDITORIA_IA.odt` una entrada breve sobre esta intervención, conservando las anteriores.

En el árbol de trabajo, sin commit en esta fecha:

- Se actualizó `AGENTS.md` de la raíz: estilo de 2.º DAM en §1, separación de funciones en §3 (Copilot programador; OpenCode analista/planificador y revisor), nuevo §4 de Codex, renumeración de §5 a §7 y corrección de la referencia interna a §7.
- Se añadieron en `AGENTS.md` §2 las reglas para ambos agentes: preguntar antes de cada cambio si se registra en `src/Cambios.md`, documentar qué, dónde y cómo se comprobó con el resultado real, y revisar y consultar antes de actualizar cualquier `CONTEXT.md` en cambios importantes.

### 2026-12-29 — Alineación de instrucciones y contexto con Fase 2

- Se actualizó `.github/copilot-instructions.md`: §2 y §3 pasan de Fase 1 a Fase 2 y dejan de prohibir JDBC/CRUD, manteniendo la restricción de usar solo JDBC y no guardar credenciales; se añadió §5 «Registro de cambios y contexto» con las mismas reglas que `AGENTS.md` §2 y precedencia de `AGENTS.md` si difieren.
- Se actualizó `Proyecto_gasolinera_v1/CONTEXT.md`: refleja la transición a Fase 2, corrige la ruta del enunciado de Fase 1 (ya no está en `src/`, se conserva en la bóveda Obsidian), cita `docs/HISTORIAS_USUARIO.md`, los enunciados de la bóveda y las skills instaladas sin seguimiento en Git, y detalla en §6 las utilidades JDBC previstas.
- Se actualizó `CONTEXT.md` de la raíz: la tabla de proyectos indica que la gasolinera está en Fase 2 en curso.

Comprobación realizada: lectura de los archivos implicados, revisión de encabezados y referencias internas con `grep`, conteo de 70 historias y 7 campos por ficha, `git diff --check` y lectura del contenido XML de `AUDITORIA_IA.odt` para confirmar la entrada añadida. No se ejecutaron `mvn test`, scripts SQL ni conexiones MySQL en estas dos tareas; por eso no se afirma ninguna comprobación nueva en servidor.

### 2026-12-30 — Verificación de la Fase 1 en una base aislada

- Se creó la base `gasolinera_verificacion` en el servidor local MySQL 8.0.46 como entorno aislado, sin modificar `gasolinera` ni `ra2_botanico`.
- Se prepararon copias temporales de `sql/01_esquema.sql`, `02_triggers.sql`, `03_datos.sql` y `04_comprobaciones.sql` fuera del repositorio, cambiando únicamente las referencias al nombre de la base (`CREATE DATABASE` y `USE`); se revisaron las copias antes de ejecutarlas. Los scripts originales no se modificaron ni ejecutaron.
- Se ejecutaron las copias en orden `01` → `04` y los casos negativos comentados uno a uno. La primera carga por tubería de PowerShell convirtió los acentos en `?`; se reinició **solo** `gasolinera_verificacion` y se recargó con redirección directa de bytes, confirmando UTF-8 correcto (`Estación Norte`). El problema estuvo en el transporte, no en los scripts.
- Se ejecutó `gasolinera.persistence.mysql.PruebaConexionMySQL.main()` usando las clases ya compiladas en `target/classes`, el driver `mysql-connector-j-9.4.0` de `~/.m2` y variables de entorno fijadas solo en ese proceso, con `GASOLINERA_DB_URL` apuntando a `gasolinera_verificacion`. No se compiló ni modificó ningún archivo del repositorio.
- Los resultados detallados están en §3.1 y el estado de `MF1-01`, `MF1-02` y `MF1-03` en §2.

## 2. Mejoras de la Fase 1

Se recogen únicamente las mejoras realizadas sobre el trabajo de la Fase 1 con evidencia en este registro. `MF1-02` y `MF1-03` quedan verificadas en MySQL 8.0.46 tras la comprobación del 2026-12-30 (§3.1); `MF1-01` sigue parcialmente verificada porque falta probar el rechazo efectivo de sus triggers.

### MF1-01 — No autosupervisión directa trasladada a triggers

- **Problema detectado:** el usuario reportó el error 3823 de MySQL 8.0.46 al ejecutar el esquema, provocado por `ck_empleado_no_autosupervision` sobre una columna implicada en la clave foránea `fk_empleado_supervisor`.
- **Modificación realizada:** se eliminó el `CHECK` incompatible y se trasladó la regla de no autosupervisión directa a los triggers `BEFORE INSERT` y `BEFORE UPDATE` de `EMPLEADO` (`trg_empleado_no_autosupervision_bi` y `trg_empleado_no_autosupervision_bu`), conservando la regla de negocio.
- **Archivos afectados:** `sql/01_esquema.sql`, `sql/02_triggers.sql` (registrado en §1, entrada `2026-11-21`).
- **Cómo se comprobó:** el error se detectó al ejecutar el usuario el esquema en MySQL 8.0.46; la corrección se revisó leyendo los scripts y, el 2026-12-30, se ejecutó `02_triggers.sql` sobre `gasolinera_verificacion` (§3.1).
- **Resultado observado:** la regla queda expresada en triggers, documentada en `docs/REGLAS_NEGOCIO.md` y `docs/MODELO_RELACIONAL.md`; ambos triggers se crearon sin error en MySQL 8.0.46.
- **Estado de verificación:** **parcialmente verificada en servidor**; queda pendiente provocar el rechazo de una autosupervisión directa, caso que no aparece en `04_comprobaciones.sql`.

### MF1-02 — Coherencia de titular y fechas de tarjeta trasladada a triggers

- **Problema detectado:** error 3823 de MySQL 8.0.46 reportado para `ck_tarjeta_titular_fechas`, por usar la columna implicada en `fk_tarjeta_cliente`.
- **Modificación realizada:** se eliminó ese `CHECK` incompatible y se trasladaron a triggers (`trg_tarjeta_titular_fechas_bi` y `trg_tarjeta_titular_fechas_bu`) las reglas: sin titular, la fecha de asignación debe ser nula; con titular, debe existir y no ser anterior a la fecha de emisión. Se revisaron otros `CHECK` del esquema para localizar incompatibilidades del mismo tipo, sin cambiar las reglas de negocio.
- **Archivos afectados:** `sql/01_esquema.sql`, `sql/02_triggers.sql`.
- **Cómo se comprobó:** el error se detectó al ejecutar el usuario el esquema en MySQL 8.0.46; se revisaron los scripts y el resto de `CHECK` y, el 2026-12-30, se ejecutaron `02_triggers.sql`, `03_datos.sql` y el caso negativo correspondiente de `04_comprobaciones.sql` sobre `gasolinera_verificacion` (§3.1).
- **Resultado observado:** las reglas se conservan mediante triggers, documentadas en `docs/REGLAS_NEGOCIO.md` y `docs/MODELO_RELACIONAL.md`; los dos triggers se crearon sin error y la tarjeta con fecha de asignación anterior a la emisión fue rechazada con `ERROR 1644 (45000)`.
- **Estado de verificación:** **verificada en MySQL 8.0.46** el 2026-12-30 sobre `gasolinera_verificacion`.

### MF1-03 — Corrección del pago parcial de la venta 3

- **Problema detectado:** los datos y comentarios de comprobación no reflejaban el pago parcial de `4.00` sobre la venta 3 (total `10.00`, estado `CONFIRMADA`).
- **Modificación realizada:** se añadió en `PAGO_VENTA` el registro con ID 6, venta 3, fecha `2026-10-11 12:05:00`, importe `4.00` y medio `EFECTIVO`; se actualizaron los comentarios y se añadió una consulta específica en `04_comprobaciones.sql` para contrastar la venta 3 (`CONFIRMADA`, total `10.00`, cobrado `4.00`) y la venta 1 (dos pagos que suman `23.00`).
- **Archivos afectados:** `sql/03_datos.sql`, `sql/04_comprobaciones.sql`.
- **Cómo se comprobó:** inicialmente por **verificación estática** del bloque de inserción y de las consultas esperadas (sin cliente MySQL disponible); el 2026-12-30 se ejecutaron las copias de `03_datos.sql` y `04_comprobaciones.sql` sobre `gasolinera_verificacion` (§3.1).
- **Resultado observado:** los valores coinciden al leer los archivos (`4.00` de `10.00` en la venta 3; `23.00` en la venta 1) y también en la base cargada: la consulta devolvió venta 1 `PAGADA` `23.00`/`23.00` y venta 3 `CONFIRMADA` `10.00`/`4.00`, con `PAGO_VENTA` = 6 filas.
- **Estado de verificación:** **verificada en MySQL 8.0.46** el 2026-12-30 sobre `gasolinera_verificacion`. En `gasolinera` (base preexistente) no se ha ejecutado nada: sigue sin incluir el pago ID 6 de `MF1-03`.

## 3. Comprobaciones y pruebas

### 3.1 Pruebas ejecutadas

- En una ejecución de Maven del 2026-11-22 se obtuvo `BUILD SUCCESS`: 9 pruebas, 0 fallos y 0 errores. Esta comprobación cubre las pruebas Java, CSV y JSON; no valida los scripts SQL en un servidor MySQL.
- El 2026-12-30 se ejecutaron copias temporales de `01`–`04` sobre `gasolinera_verificacion` (MySQL 8.0.46), sin tocar `gasolinera` ni `ra2_botanico` (detalle de la preparación en §1). Resultados reales:
  - `01`: 21 tablas base, todas `InnoDB`, `utf8mb4` / `utf8mb4_0900_ai_ci`.
  - `02`: 9 triggers creados sin error.
  - `03`: 118 registros en total; `linea_venta` = 10, `pago_venta` = 6, `historial_precio` = 1.
  - `04`: `tablas_del_diseno` = 21; venta 1 `PAGADA` `23.00`/cobrado `23.00`; venta 3 `CONFIRMADA` `10.00`/cobrado `4.00`; `importe_total = suma_lineas` en las 6 ventas; cero filas en la comprobación de devoluciones excedidas; 1 entrada de historial para el producto 6 (`15.00 → 15.50`).
  - Prueba de `ROLLBACK`: durante la transacción, precio `16.00` y 2 entradas de historial; tras `ROLLBACK`, precio `15.50` y 1 entrada.
  - Casos negativos ejecutados individualmente (7, todos rechazados): `1062` estación duplicada, `1452` FK de surtidor, `1062` inscripción duplicada, `1644` fecha de asignación de tarjeta, `3819` `ck_linea_importe`, `1644` `UPDATE` de historial y `1644` `DELETE` de historial.
- El 2026-12-30 se ejecutó `PruebaConexionMySQL.main()` contra `gasolinera_verificacion` con las clases ya compiladas y sin modificar archivos: salida «Conexión con MySQL correcta», código de salida `0`.

### 3.2 Comprobaciones estáticas

- Para la corrección del pago parcial de la venta 3 se verificaron estáticamente el bloque de inserción y las consultas esperadas; el detalle y el resultado observado están en `MF1-03` (§2). La ejecución real en MySQL quedó comprobada el 2026-12-30 (§3.1).
- En las tareas del 2026-12-29 se realizó la comprobación de lectura, encabezados, referencias internas, conteo de historias, `git diff --check` y contenido de `AUDITORIA_IA.odt` que se detalla en §1; no se ejecutaron `mvn test`, scripts SQL ni conexiones MySQL.

### 3.3 Pruebas pendientes

- La ejecución conjunta de `01_esquema.sql`, `02_triggers.sql`, `03_datos.sql` y `04_comprobaciones.sql` sobre una instancia limpia queda comprobada **solo** en `gasolinera_verificacion` (2026-12-30, §3.1); **no** se han ejecutado sobre `gasolinera` ni sobre el entorno de entrega.
- Quedan pendientes los casos negativos de los triggers no incluidos en `04_comprobaciones.sql` (`trg_empleado_no_autosupervision_bi/_bu` y `trg_asignacion_funcion_bi/_bu`), la revisión completa de los casos mínimos de datos del enunciado y las pruebas Java/MySQL de Fase 2 (bloqueos, transacciones y triggers desde la aplicación).

## 4. Pendiente de realizar

### 4.1 Fase 1

- Repetir la verificación sobre la base `gasolinera` o sobre el entorno de entrega solo si el usuario lo autoriza: la comprobación del 2026-12-30 se hizo en `gasolinera_verificacion` y `gasolinera` conserva sus datos anteriores (sin el pago ID 6 de `MF1-03`).
- Probar individualmente el rechazo de los triggers aún no cubiertos por `04_comprobaciones.sql` (no autosupervisión directa y datos específicos de `ASIGNACION_FUNCION`).
- Contrastar en la base cargada todos los casos mínimos de datos requeridos por el enunciado, incluidas las cantidades mínimas por tabla principal y las diez líneas de venta (este último ya comprobado: `linea_venta` = 10 en `gasolinera_verificacion`).
- Completar la evidencia de las tres intervenciones de IA exigidas por el enunciado. `docs/AUDITORIA_IA.odt` contiene un registro de intervenciones, pero cualquier detalle de OpenCode que no esté respaldado por su informe o registro original debe seguir marcado como pendiente; no se le atribuyen cambios sin evidencia.

### 4.2 Fase 2

- Implementar las 70 historias de `docs/HISTORIAS_USUARIO.md` y ajustar los nombres previstos de clases y métodos a los que se escriban de verdad.
- Trasladar a la memoria de Fase 2 la tabla de seguimiento de mejoras de Fase 1 (§2 de este archivo: identificador, dónde se cambió, comprobación y resultado observado) y redactar los 5 casos de uso del §6 del enunciado.
- Completar las explicaciones técnicas del §3 del enunciado y actualizar `README.md`, que todavía describe el proyecto como Fase 1 sin CRUD.
- Corregir la nota de `docs/HISTORIAS_USUARIO.md` §0: `grill-with-docs` ya está instalada en `.opencode/skills/` y `.github/skills/`, aunque esas carpetas siguen sin seguimiento en Git.
- Registrar en Git las instrucciones y documentación pendientes de commit (`AGENTS.md` y carpetas de skills), si el usuario lo autoriza.
- Comprobar en servidor los bloqueos, las transacciones y los triggers desde la aplicación; la prueba de conexión JDBC ya está comprobada el 2026-12-30 contra `gasolinera_verificacion` (§3.1), y las consultas y operaciones CRUD JDBC siguen pendientes de implementar.
- Actualizar con los resultados reales de la verificación del 2026-12-30 los documentos que correspondan (`README.md`, `arquitectura.md`, `CONTEXT.md` y `docs/AUDITORIA_IA.odt`), cuando el usuario lo autorice.

### 2026-12-30 — Implementación de HU-67: utilidad para la base de pruebas

- Se creó `UtilidadBaseDatos`, ejecutable independientemente con los argumentos `preparar` o `restablecer`. Ambos recrean exclusivamente `gasolinera_verificacion`, cargan el esquema, los triggers y los datos desde los scripts originales adaptados en memoria, y verifican las 21 tablas, los 9 triggers y las 118 filas esperadas.
- Se amplió `ConexionMySQL` para validar que la URL apunta exactamente a `gasolinera_verificacion`, rechazar parámetros adicionales en la URL y comprobar el catálogo JDBC antes de continuar. Las sentencias de base usan nombres fijos; los scripts se leen en UTF-8 y se procesan con soporte para `DELIMITER //`, comentarios y cadenas.
- Archivos modificados: `src/main/java/gasolinera/persistence/mysql/ConexionMySQL.java`, `src/main/java/gasolinera/persistence/mysql/UtilidadBaseDatos.java`, `src/test/java/gasolinera/persistence/mysql/UtilidadBaseDatosTest.java`, `README.md`, `src/Cambios.md` y `docs/AUDITORIA_IA.odt`.
- Comprobaciones: la compilación de IntelliJ terminó correctamente; 15 pruebas JUnit (6 nuevas de HU-67 y 9 existentes de dominio y persistencia) terminaron correctamente. La orden `mvn test` no estuvo disponible porque Maven no está en `PATH`.
- Pendiente: no se ejecutó la utilidad contra MySQL porque las variables JDBC no estaban configuradas en el proceso. No se restableció ninguna base; quedan pendientes la ejecución de `preparar`/`restablecer`, la segunda preparación y la verificación real de tablas, triggers, datos y preservación de las otras bases.

### 2026-12-30 — Implementación de HU-68: resumen de ticket mediante procedimiento

- Se creó `sql/05_procedimiento_resumen_ticket.sql` con `sp_resumen_ticket`, que devuelve total, pagos acumulados, devoluciones acumuladas y pendiente de devolución para una referencia de ticket.
- Se integró el script en `UtilidadBaseDatos`, que lo instala al preparar/restablecer la base de pruebas y comprueba su existencia. Se añadió la persistencia JDBC `LlamadaProcedimiento`, el resultado `ResumenTicket`, el contrato `ResumenTicketRepository` y el servicio `ServicioVenta`. El menú ofrece la consulta como opción 6 tras elegir CSV o JSON.
- Archivos creados: `sql/05_procedimiento_resumen_ticket.sql`, `src/main/java/gasolinera/domain/sales/ResumenTicket.java`, `src/main/java/gasolinera/repository/ResumenTicketRepository.java`, `src/main/java/gasolinera/persistence/mysql/LlamadaProcedimiento.java`, `src/main/java/gasolinera/service/ServicioVenta.java`, `src/test/java/gasolinera/ServicioVentaTest.java` y `src/test/java/gasolinera/console/AplicacionConsolaTest.java`.
- Archivos modificados: `src/main/java/gasolinera/persistence/mysql/UtilidadBaseDatos.java`, `src/main/java/gasolinera/console/AplicacionConsola.java`, `src/test/java/gasolinera/persistence/mysql/UtilidadBaseDatosTest.java`, `docs/HISTORIAS_USUARIO.md`, `docs/MEMORIA_FASE2.md`, `README.md`, `arquitectura.md`, los `CONTEXT.md` de la raíz y del proyecto, este registro y `docs/AUDITORIA_IA.odt`.
- Tras la autorización del usuario, se actualizaron ambos `CONTEXT.md` para diferenciar HU-67 y HU-68 implementadas del CRUD, HU-69/HU-70 y las comprobaciones MySQL que siguen pendientes.
- Comprobaciones: compilación de las clases y pruebas con Java 21; 21 pruebas JUnit ejecutadas, 0 fallos. `mvn` no está disponible en `PATH`.
- Pendiente: no se pudo instalar ni ejecutar el procedimiento contra MySQL porque las variables JDBC no están configuradas en este entorno. No se ejecutó `preparar` ni `restablecer`; la prueba de resultado real desde `gasolinera_verificacion` queda pendiente.
