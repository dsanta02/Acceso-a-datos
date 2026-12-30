# Catálogo de historias de usuario — Gasolinera con MySQL, Fase 2

> Todas las historias están **pendientes de implementar**. Este documento es el análisis y el catálogo previo a la programación de la Fase 2.
> El catálogo inicial se redactó sin ejecutar SQL. El análisis global posterior se ha guiado con `grill-with-docs` (`grilling` y `domain-modeling`), instalada en `.opencode/skills/` y `.github/skills/`. La verificación de la Fase 1 en `gasolinera_verificacion` (2026-12-30) está registrada en `src/Cambios.md`; los cinco casos de uso y el seguimiento de mejoras `MF1` están en `docs/MEMORIA_FASE2.md`.

## 0. Cómo leer el catálogo

Cada historia tiene los mismos campos, en frases cortas:

- **Apartado:** sección del enunciado de Fase 1 que cubre.
- **Quiero:** qué consigue el usuario.
- **Condiciones:** qué debe cumplirse para aceptar la operación.
- **Menú:** desde qué opción se inicia y cómo se comprueba el resultado.
- **Rechazos:** situaciones que la aplicación debe rechazar.
- **Control:** qué comprueba Java y qué comprueba MySQL.
- **Clases y métodos:** dónde se prevé implementar.

**Menú propuesto** (se ampliará `gasolinera.console.AplicacionConsola`, que hoy solo tiene 5 opciones y `0. Salir`):

| Código | Opción del menú principal | Historias |
|---|---|---|
| `M1` | Estaciones y surtidores | HU-01 a HU-06, HU-73 |
| `M2` | Personal y funciones | HU-07 a HU-16, HU-72 |
| `M3` | Clientes y tarjetas | HU-17 a HU-24, HU-73 |
| `M4` | Productos y precios | HU-25 a HU-32, HU-71 |
| `M5` | Proveedores y acuerdos | HU-33 a HU-38 |
| `M6` | Campañas | HU-39 a HU-43, HU-73 |
| `M7` | Ventas y cobros | HU-44 a HU-52 |
| `M8` | Devoluciones | HU-53 a HU-59 |
| `M9` | Incidencias | HU-60 a HU-63, HU-73 |
| `M10` | CSV/JSON y pagos antiguos | HU-64 a HU-66 |
| `M11` | Utilidades y demostración JDBC | HU-67 a HU-70 |
| `0` | Salir | — |

**Nombres previstos para el código nuevo** (no existen todavía):

- Servicios en `gasolinera.service`: los **9 servicios por área** del catálogo (`ServicioEstacion`, `ServicioPersonal`, `ServicioCliente`, `ServicioCatalogo`, `ServicioProveedor`, `ServicioCampana`, `ServicioVenta`, `ServicioDevolucion`, `ServicioIncidencia`). Cada regla de negocio tiene **una sola implementación** en su servicio.
- Repositorios JDBC en `gasolinera.persistence.mysql`, **agrupados por área** (no uno por tabla): `EstacionRepositoryJDBC`, `PersonalRepositoryJDBC`, `ClienteRepositoryJDBC`, `CatalogoRepositoryJDBC`, `ProveedorRepositoryJDBC`, `CampanaRepositoryJDBC`, `VentaRepositoryJDBC`, `DevolucionRepositoryJDBC`, `IncidenciaRepositoryJDBC`, además de `UtilidadBaseDatos`, `LlamadaProcedimiento` y un apoyo común para abrir conexiones y gestionar transacciones.
- Las entidades de `gasolinera.domain.*` y `gasolinera.model.*` ya existen y se reutilizan con la adaptación mínima de carga indicada en las reglas comunes.

**Notas de análisis y decisiones aplicadas:**

- El análisis global de Fase 2 se ha realizado con la skill `grill-with-docs` de Matt Pocock (`grilling` y `domain-modeling`), presente en `.opencode/skills/` y `.github/skills/`.
- El inventario de 69 historias de GitHub Copilot citado en el enunciado no está en el repositorio ni en la bóveda. Este catálogo es propio: conserva las 70 historias revisadas (`HU-01` a `HU-70`) y añade solo **3 historias** con escenarios ausentes (`HU-71` a `HU-73`), con un total de **73 historias**.
- Decisiones aprobadas en la ronda 1 de `grilling`: reglas agregadas en servicios Java con protocolo común de transacciones y bloqueos (§1); `gasolinera_verificacion` como única base permitida para `HU-67`; adaptación de los scripts en memoria sin modificar los originales ni usar `mysql.exe`; servicios por área y repositorios JDBC agrupados; adaptación mínima de entidades para reconstrucción desde `ResultSet` conservando precios históricos; CSV, JSON y `Pagos` independientes sin migración automática.

**Reglas comunes a todas las historias JDBC:**

- **Recursos y valores:** `try-with-resources` para `Connection`, `Statement`, `PreparedStatement`, `CallableStatement` y `ResultSet`; los valores se parametrizan siempre con `PreparedStatement` (el DDL de `HU-67` usa `Statement`). Se cierran los recursos también cuando ocurre un error.
- **Protocolo único de integridad y concurrencia (Q2):** toda regla que agrega varias filas o compite con otra ejecución bloquea primero la fila padre con `SELECT ... FOR UPDATE`, **vuelve a leer y validar dentro de la misma transacción**, y confirma o revierte todo junto. Java emite el bloqueo y decide la regla; MySQL aporta `PK`, `UNIQUE`, `FK`, `NOT NULL`, `CHECK`, los 9 triggers existentes y el bloqueo solicitado. No se añaden triggers nuevos sin autorización.
- **Reconstrucción desde `ResultSet` (Fase 2 §3.3, Q6):** se hacen varias consultas ordenadas y se cachea cada entidad por su ID técnico en `Map<Integer, T>` para no duplicar objetos; los importes y precios cobrados se leen tal cual, sin recalcularlos con el catálogo vigente.
- **Aislamiento de la base principal (Q3, Q4):** `gasolinera_verificacion` es la única base permitida para preparar y restablecer; los scripts `sql/01`–`03` se leen en UTF-8 y se adaptan en memoria (nombre de base, sin `USE`, sin `DELIMITER`), sin tocar los originales ni invocar `mysql.exe`.
- **Compatibilidad (Q7):** CSV, JSON y `Pagos` siguen funcionando con sus archivos y modelos actuales, sin migración automática a MySQL.
- **Memoria:** los cinco casos de uso y el seguimiento de mejoras `MF1` están en `docs/MEMORIA_FASE2.md`.

## 1. Inventario de requisitos: qué controla Java y qué controla MySQL

| Regla o requisito | Java (servicio, dominio y bloqueo emitido) | MySQL (restricciones, triggers y bloqueo solicitado) | Historias |
|---|---|---|---|
| Alta conjunta de estación + configuración + surtidor | Agrupa los tres datos, bloquea y usa una transacción | `UNIQUE`, `FK`, `CHECK`; aplica el bloqueo y `commit`/`rollback` | HU-01, HU-70 |
| Alta conjunta de producto + primer acuerdo | Agrupa producto y acuerdo en una transacción | `UNIQUE`, `FK`, `CHECK` | HU-71 |
| No borrar el último surtidor | Emite `SELECT ... FOR UPDATE` sobre la estación, cuenta y decide | Aplica el bloqueo, `FK` y `RESTRICT`; no cuenta surtidores por sí sola | HU-06 |
| Sin ciclos indirectos de supervisión | Recorre la cadena con bloqueo y rechaza ciclos de cualquier longitud | Trigger rechaza autosupervisión directa; aplica el bloqueo solicitado | HU-16 |
| Sin periodos solapados de una misma función | `ServicioPersonal.validarSolapamiento` compara intervalos con bloqueo del empleado | `CHECK` de fechas ordenadas; aplica el bloqueo solicitado | HU-10 a HU-15 |
| Catálogo de `FUNCION` y nuevas condiciones | Gestiona catálogo y valida campos específicos | Triggers actuales solo conocen 4 códigos (ampliar con autorización) | HU-72 |
| Proveedor y producto con al menos un acuerdo | Exige acuerdo en altas; bloquea padres y cuenta antes de borrar | `UNIQUE`, `FK`, `CHECK`; aplica el bloqueo y `RESTRICT` | HU-33, HU-37, HU-38, HU-71 |
| Bajas ordinarias con dependencias | Comprueba dependencias y bloquea padres en transacción | `RESTRICT` y `SET NULL` en supervisión e incidencia | HU-73 |
| Venta confirmada solo con líneas y total correcto | Calcula el total, bloquea cabecera y confirma todo junto | `UNIQUE`, `FK`, `CHECK`; aplica el bloqueo y `RESTRICT` | HU-48, HU-52 |
| Venta pagada solo si los pagos suman el total | Bloquea la venta, suma pagos y decide bajo transacción | `CHECK` de cada pago; mantiene estados y bloqueo solicitado | HU-49, HU-50 |
| Devoluciones sobre venta pagada y sin pasar el límite | Una sola implementación en `ServicioDevolucion.registrar` con bloqueo de venta y línea y reintegro acumulado | `CHECK` de cada fila; aplica el bloqueo solicitado | HU-53 a HU-59 |
| Modalidad y precisión en líneas y devoluciones | `ProductoEnvasado`, `ProductoGranel` y `Producto.calcularImporte` validan antes de escribir | `CHECK` de positividad y escala máxima de columna; no consulta modalidad | HU-31, HU-45, HU-46, HU-54, HU-55 |
| Tarjetas emitidas ≤ cantidad del lote | Bloquea el lote, cuenta y decide en la misma transacción | `UNIQUE`, `FK`; aplica el bloqueo solicitado | HU-22, HU-23 |
| Historial de precios por trigger | Lee y muestra el historial; no inserta ni edita filas | Trigger `AFTER UPDATE` y triggers que protegen el historial | HU-28 a HU-30, HU-32, HU-69 |
| Reconstrucción sin duplicar objetos | Consultas ordenadas y `Map<Integer, T>` por ID técnico | Devuelve filas de las tablas relacionadas | HU-02, HU-08, HU-18, HU-51 |
| Unicidad, referencias y valores de una fila | Validación de dominio antes de enviar datos | `PK`, `UNIQUE`, `FK`, `NOT NULL`, `CHECK` y triggers | Todas |
| Compatibilidad CSV, JSON y `Pagos` | Conserva `Clientes`, `Pagos`, CSV y JSON sin migración | `CLIENTE` y `PAGO_REPOSTAJE` separados de `PAGO_VENTA` | HU-64 a HU-66 |
| JDBC: conexión, DDL, procedimiento, transacciones | `try-with-resources`, `PreparedStatement`, `CallableStatement`, `Statement` para DDL | Base `gasolinera_verificacion`, procedimiento almacenado, `commit`/`rollback` | HU-67 a HU-70 |

---

## 2. Catálogo de historias de usuario

### Bloque 1 · Estaciones, configuración y surtidores (HU-01 a HU-06)

**HU-01 · Alta conjunta de estación**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** dar de alta una estación con su ficha de facturación y al menos un surtidor en una sola operación.
- **Condiciones:** código interno único, nombre, dirección, teléfono y fecha de apertura; una sola configuración con código único, serie, siguiente número > 0 y texto de pie; al menos un surtidor con código de equipo único, número visible > 0 único dentro de la estación, combustible `GASOLINA`/`DIESEL` y estado `OPERATIVO`/`AVERIADO`/`MANTENIMIENTO`. Se confirma todo junto o no se guarda nada.
- **Menú:** `M1 → 1. Alta conjunta de estación`; comprobar con `M1 → 2. Consultar estaciones`: aparecen la ficha y sus surtidores.
- **Rechazos:** estación sin ficha ni surtidor, ficha repetida o compartida, código de estación o equipo duplicado, número visible ≤ 0 o repetido en la estación, combustible o estado no permitidos, fallo en el último *insert* (nada queda guardado).
- **Control:** Java bloquea y agrupa la operación en una transacción con `commit`/`rollback`; MySQL aplica `UNIQUE`, `FK`, `CHECK` y el bloqueo solicitado.
- **Clases y métodos previstos:** `Estacion`, `ConfiguracionFacturacion`, `Surtidor`; `ServicioEstacion.altaConjunta`; `EstacionRepositoryJDBC.insertarConjunto`.

**HU-02 · Consultar estaciones**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** listar estaciones y buscar una por código, nombre o código de ficha de facturación para ver su configuración y surtidores.
- **Condiciones:** se muestra cada estación con su ficha (incluido `CONFIGURACION_FACTURACION.codigo`, que usa soporte) y la lista de surtidores; la búsqueda es exacta por código y parcial por nombre, y devuelve vacío sin coincidencias.
- **Menú:** `M1 → 2. Consultar estaciones`; elegir «Listar», «Buscar por código/nombre» o «Buscar por código de configuración».
- **Rechazos:** código, nombre o ficha inexistente (mensaje claro, sin error de aplicación).
- **Control:** Java lee en varias consultas ordenadas y cachea por ID técnico en `Map<Integer, T>` para reconstruir estación, ficha y surtidores sin duplicar objetos (ejemplo de Fase 2 §3.3); MySQL filtra con `WHERE` parametrizado sin repetir filas padres.
- **Clases y métodos previstos:** `Estacion`, `ConfiguracionFacturacion`, `Surtidor`; `ServicioEstacion.consultar`, `buscarPorCodigo`, `buscarPorCodigoConfiguracion`; `EstacionRepositoryJDBC.listarConDetalle`.

**HU-03 · Modificar datos de estación**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** corregir el nombre, la dirección, el teléfono o la fecha de apertura de una estación.
- **Condiciones:** la estación debe existir; los datos obligatorios no quedan vacíos.
- **Menú:** `M1 → 3. Modificar estación`; después, `M1 → 2` muestra los datos actualizados.
- **Rechazos:** estación inexistente, campo obligatorio vacío, cambio del código interno (prohibición de negocio: `ESTACION.codigo` no es FK de ninguna tabla).
- **Control:** Java valida los datos; MySQL comprueba existencia y `NOT NULL`.
- **Clases y métodos previstos:** `Estacion`; `ServicioEstacion.modificar`; `EstacionRepositoryJDBC.actualizar`.

**HU-04 · Modificar la configuración de facturación**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** cambiar la serie, el siguiente número de ticket o el texto del pie de justificante.
- **Condiciones:** una estación tiene exactamente una ficha; el siguiente número debe ser positivo; el código de configuración es único.
- **Menú:** `M1 → 4. Modificar configuración`; comprobar con `M1 → 2`.
- **Rechazos:** ficha inexistente, siguiente número ≤ 0, código de configuración repetido.
- **Control:** Java valida el rango; MySQL aplica `UNIQUE` y `CHECK`.
- **Clases y métodos previstos:** `ConfiguracionFacturacion`; `ServicioEstacion.modificarConfiguracion`; `EstacionRepositoryJDBC.actualizarConfiguracion`.

**HU-05 · Alta y modificación de surtidor**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** registrar un surtidor más o cambiar su estado, combustible o número visible.
- **Condiciones:** código de equipo único en toda la empresa; número visible > 0 y único dentro de esa estación (puede repetirse en otra estación); combustible `GASOLINA`/`DIESEL` y estado `OPERATIVO`/`AVERIADO`/`MANTENIMIENTO`. Un surtidor averiado sigue perteneciendo a su estación.
- **Menú:** `M1 → 5. Gestionar surtidores`; comprobar con `M1 → 2`.
- **Rechazos:** estación inexistente, código de equipo repetido, número visible ≤ 0 o repetido en la misma estación, combustible o estado fuera de los valores permitidos.
- **Control:** Java valida los valores; MySQL aplica `UNIQUE`, `FK` y `CHECK`.
- **Clases y métodos previstos:** `Surtidor`, `EstadoSurtidor`, `Combustible`; `ServicioEstacion.altaSurtidor`, `modificarSurtidor`; `EstacionRepositoryJDBC.guardarSurtidor`.

**HU-06 · Baja de surtidor y protección del último**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** retirar un surtidor, pero nunca dejar una estación sin ninguno.
- **Condiciones:** antes de borrar se bloquea la fila de la estación y se cuenta cuántos surtidores quedan; el borrado se hace en la misma transacción.
- **Menú:** `M1 → 6. Dar de baja surtidor`; comprobar con `M1 → 2`: la estación sigue teniendo al menos un surtidor.
- **Rechazos:** intentar borrar el último surtidor, surtidor inexistente, dependencias con `ON DELETE RESTRICT` (no hay FKs desde `VENTA` ni `PAGO_VENTA` hacia `SURTIDOR`).
- **Control:** Java emite `SELECT ... FOR UPDATE` sobre la estación, vuelve a contar y decide dentro de la transacción; MySQL aplica el bloqueo solicitado y `RESTRICT`.
- **Clases y métodos previstos:** `Surtidor`; `ServicioEstacion.bajaSurtidor`; `EstacionRepositoryJDBC.eliminarSurtidorProtegido`.

### Bloque 2 · Personal, funciones y supervisión (HU-07 a HU-16)

**HU-07 · Alta de empleado**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** registrar un empleado con su estación y, si procede, su supervisor.
- **Condiciones:** número interno único, documento, nombre, al menos un medio de contacto, fecha de incorporación y estación existente; el supervisor, si se indica, debe existir. Puede no tener funciones al principio.
- **Menú:** `M2 → 1. Alta de empleado`; comprobar con `M2 → 2. Consultar empleados`.
- **Rechazos:** número interno o documento repetidos, sin teléfono ni email, estación o supervisor inexistente, empleado que se supervisa a sí mismo.
- **Control:** Java valida los datos y la cadena de supervisión; MySQL aplica `UNIQUE` en número y documento, `FK` y trigger de autosupervisión directa.
- **Clases y métodos previstos:** `Empleado`; `ServicioPersonal.altaEmpleado`; `PersonalRepositoryJDBC.insertarEmpleado`.

**HU-08 · Consultar empleados**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** listar o buscar empleados y ver su estación, supervisor y funciones.
- **Condiciones:** se muestra el supervisor actual y el historial de funciones con fechas y condiciones; la búsqueda es exacta por número y parcial por nombre.
- **Menú:** `M2 → 2. Consultar empleados`; elegir «Listar» o «Buscar por número/nombre».
- **Rechazos:** empleado inexistente (mensaje claro).
- **Control:** Java carga los empleados en orden jerárquico (`Empleado.supervisor` es `final`) y cachea por ID en `Map<Integer, T>` para reconstruir supervisor y asignaciones sin duplicados (Fase 2 §3.3); MySQL devuelve las filas relacionadas.
- **Clases y métodos previstos:** `Empleado`, `AsignacionFuncion`; `ServicioPersonal.consultar`; `PersonalRepositoryJDBC.listarConDetalle`.

**HU-09 · Modificar empleado y cambiar de estación**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** actualizar los datos de contacto o cambiar la estación de adscripción de un empleado.
- **Condiciones:** se conservan el número interno, la identidad, la antigüedad y la autoría de sus ventas anteriores.
- **Menú:** `M2 → 3. Modificar empleado`; comprobar con `M2 → 2` y con el listado de ventas antiguas (`M7 → 5`).
- **Rechazos:** estación inexistente, documento repetido, quitar todos los medios de contacto, cambiar el número interno.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` de documento y mantiene las FKs de las ventas anteriores.
- **Clases y métodos previstos:** `Empleado`; `ServicioPersonal.modificar`; `PersonalRepositoryJDBC.actualizarEmpleado`.

**HU-10 · Asignar función de cajero**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `CAJERO` con su límite autorizado para devoluciones.
- **Condiciones:** fechas ordenadas (`fecha_fin >= fecha_inicio`) y límite > 0; se guarda la fecha de inicio y la de fin cuando termine. Los periodos se comparan como intervalos semiabiertos `[inicio, fin)`: `fecha_fin` puede coincidir con el `fecha_inicio` del siguiente periodo sin solaparse; `fecha_fin` nula significa periodo abierto.
- **Menú:** `M2 → 4. Asignar función`; elegir `CAJERO`; comprobar con `M2 → 2`.
- **Rechazos:** fechas invertidas, límite ≤ 0, campos específicos faltantes o de otra función, solapamiento con otro periodo de `CAJERO` (criterio común de `ServicioPersonal.validarSolapamiento`).
- **Control:** Java bloquea al empleado, revalida fechas, campos y solapamiento en la misma transacción; MySQL aplica trigger de campos por función, `CHECK` de fechas y el bloqueo solicitado.
- **Clases y métodos previstos:** `Funcion`, `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`, `validarSolapamiento`; `PersonalRepositoryJDBC.insertarAsignacion`, `asignacionSolapada`.

**HU-11 · Asignar función de expendedor**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `EXPENDEDOR` con número y caducidad de la acreditación para combustibles.
- **Condiciones:** para `EXPENDEDOR`, número de acreditación y fecha de caducidad son **obligatorios los dos** y la caducidad debe ser posterior al inicio; para las otras funciones, ambos quedan nulos. Intervalos semiabiertos `[inicio, fin)` según HU-10.
- **Menú:** `M2 → 4. Asignar función`; elegir `EXPENDEDOR`.
- **Rechazos:** acreditación incompleta (uno de los dos campos ausente), caducidad no posterior al inicio, fechas invertidas, campos de otra función, solapamiento de la misma función.
- **Control:** Java valida la pareja, la caducidad y el solapamiento con bloqueo del empleado; MySQL aplica `CHECK` y los triggers `trg_asignacion_funcion_bi/bu`.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`; `PersonalRepositoryJDBC.insertarAsignacion`.

**HU-12 · Asignar función de responsable de tienda**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `RESPONSABLE_TIENDA` con su presupuesto autorizado de compras.
- **Condiciones:** presupuesto > 0, fechas ordenadas e intervalos semiabiertos según HU-10.
- **Menú:** `M2 → 4. Asignar función`; elegir `RESPONSABLE_TIENDA`.
- **Rechazos:** presupuesto ≤ 0, fechas invertidas, campos de otra función, solapamiento de la misma función.
- **Control:** Java valida datos y solapamiento con bloqueo del empleado; MySQL aplica `CHECK`, trigger y el bloqueo solicitado.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`; `PersonalRepositoryJDBC.insertarAsignacion`.

**HU-13 · Asignar función de jefe de estación**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `JEFE_ESTACION` con su nivel de autorización para operaciones excepcionales.
- **Condiciones:** nivel > 0, fechas ordenadas e intervalos semiabiertos según HU-10.
- **Menú:** `M2 → 4. Asignar función`; elegir `JEFE_ESTACION`.
- **Rechazos:** nivel ≤ 0, fechas invertidas, campos de otra función, solapamiento de la misma función.
- **Control:** Java valida datos y solapamiento con bloqueo del empleado; MySQL aplica `CHECK`, trigger y el bloqueo solicitado.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`; `PersonalRepositoryJDBC.insertarAsignacion`.

**HU-14 · Retirar y recuperar una función**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** cerrar un periodo de función y volver a asignarla después con otras condiciones.
- **Condiciones:** «periodo histórico cerrado» significa una asignación que ya tiene `fecha_fin` registrada; una vez cerrada no se edita ni se borra desde la aplicación (protección en `ServicioPersonal`, sin trigger nuevo en `ASIGNACION_FUNCION`). Se guarda la fecha de fin del periodo anterior; el historial queda intacto; no se crea otro empleado ni cambia la autoría de sus operaciones.
- **Menú:** `M2 → 5. Cerrar función` y `M2 → 4. Asignar función`; comprobar con `M2 → 2`: aparecen los dos periodos.
- **Rechazos:** fecha de fin anterior a la de inicio, nuevo periodo solapado con el anterior (intervalos semiabiertos `[inicio, fin)`), intentar modificar o borrar un periodo histórico cerrado.
- **Control:** Java bloquea al empleado, revalida el solapamiento y protege el periodo cerrado en la misma transacción; MySQL aplica `CHECK`, `FK` y el bloqueo solicitado.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.cerrarFuncion`, `validarSolapamiento`; `PersonalRepositoryJDBC.actualizarAsignacion`.

**HU-15 · Funciones simultáneas, sin funciones y sin solapamientos**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** permitir varias funciones distintas a la vez y periodos sin función, pero no dos periodos de la misma función que se crucen.
- **Condiciones:** la comparación se hace por pareja empleado + función con intervalos semiabiertos `[inicio, fin)` (una fecha de fin igual al siguiente inicio no se cruza); funciones diferentes pueden solaparse; un cierre y una nueva asignación simultáneos sobre el mismo empleado se serializan bloqueando su fila.
- **Menú:** `M2 → 4. Asignar función` y `M2 → 2. Consultar empleados`: comprobar un empleado con dos funciones a la vez y otro sin funciones, incluido el caso de fechas contiguas.
- **Rechazos:** dos periodos de la misma función con fechas que se cruzan, fechas invertidas, carrera entre cierre y nueva asignación.
- **Control:** Java emite `SELECT ... FOR UPDATE` sobre el empleado, vuelve a leer y comprueba intervalos con la única implementación `ServicioPersonal.validarSolapamiento`; MySQL aplica el bloqueo y `CHECK`.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.validarSolapamiento`; `PersonalRepositoryJDBC.asignacionSolapada`, `cargarEmpleadoBloqueado`.

**HU-16 · Gestionar la supervisión sin ciclos**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar, cambiar o quitar el supervisor de un empleado, con un máximo de uno.
- **Condiciones:** un empleado puede no tener supervisor o tener uno; una persona puede supervisar a varios o a ninguno. Antes de guardar se bloquean el empleado afectado y su supervisor propuesto, se recorre la cadena completa y se comprueba que no aparece el propio empleado, para detectar ciclos indirectos de cualquier longitud (A→B→A, A→B→C→A, …); todo en la misma transacción.
- **Menú:** `M2 → 6. Cambiar supervisor`; comprobar con `M2 → 2`: se ve la jerarquía y quién no tiene supervisor.
- **Rechazos:** autosupervisión, ciclo indirecto de dos o más nodos, supervisor inexistente, cambios simultáneos que cierren un ciclo.
- **Control:** Java bloquea ambas filas y recorre la jerarquía antes de escribir; MySQL rechaza autosupervisión directa por trigger y aplica el bloqueo solicitado.
- **Clases y métodos previstos:** `Empleado`; `ServicioPersonal.cambiarSupervisor`; `PersonalRepositoryJDBC.cargarSupervisionBloqueada`, `actualizarSupervisor`.

### Bloque 3 · Clientes y tarjetas (HU-17 a HU-24)

**HU-17 · Alta de cliente registrado**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** registrar un cliente con código único, nombre y al menos un medio de contacto.
- **Condiciones:** la matrícula es opcional y única si se indica; al menos un medio de contacto (teléfono o email) es obligatorio. Si el cliente conserva un identificador de los archivos heredados, se guarda en `CLIENTE.id_cliente_antiguo` sin reinterpretarlo ni transformarlo.
- **Menú:** `M3 → 1. Alta de cliente`; comprobar con `M3 → 2. Consultar clientes`.
- **Rechazos:** código repetido, matrícula repetida, `id_cliente_antiguo` repetido, sin teléfono ni email.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` en código, matrícula e identificador antiguo, y `CHECK` de contacto.
- **Clases y métodos previstos:** `Cliente`; `ServicioCliente.alta`; `ClienteRepositoryJDBC.insertar`.

**HU-18 · Consultar clientes**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** listar o buscar clientes por código, nombre o matrícula.
- **Condiciones:** se muestra también si tienen tarjeta y en qué campañas participan; la búsqueda es exacta por código o matrícula y parcial por nombre, y devuelve vacío sin coincidencias.
- **Menú:** `M3 → 2. Consultar clientes`; elegir filtro.
- **Rechazos:** búsqueda sin coincidencias (mensaje claro).
- **Control:** Java consulta por separado y cachea por ID en `Map<Integer, T>` para adjuntar tarjeta e inscripciones sin duplicar filas de cliente (Fase 2 §3.3); MySQL filtra con `WHERE` parametrizado.
- **Clases y métodos previstos:** `Cliente`; `ServicioCliente.consultar`, `buscar`; `ClienteRepositoryJDBC.listarConDetalle`.

**HU-19 · Modificar datos de cliente**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** corregir el nombre o los datos de contacto de un cliente registrado.
- **Condiciones:** se conservan su código, `CLIENTE.id_cliente_antiguo` sin reinterpretar, sus tarjetas, sus campañas y sus ventas anteriores.
- **Menú:** `M3 → 3. Modificar cliente`; comprobar con `M3 → 2`.
- **Rechazos:** cliente inexistente, quitar todos los medios de contacto, repetir matrícula o identificador antiguo.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE`, `CHECK` y `FK`.
- **Clases y métodos previstos:** `Cliente`; `ServicioCliente.modificar`; `ClienteRepositoryJDBC.actualizar`.

**HU-20 · Registrar un lote de tarjetas**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** registrar un lote recibido antes de entregar sus tarjetas.
- **Condiciones:** cantidad > 0, estado `ABIERTO` o `CERRADO`; las tarjetas del lote quedan inicialmente sin titular y con su fecha de emisión.
- **Menú:** `M3 → 4. Alta de lote`; comprobar con `M3 → 5. Consultar lotes y tarjetas`.
- **Rechazos:** cantidad ≤ 0, estado fuera de `ABIERTO`/`CERRADO`, referencia de lote repetida.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` y `CHECK`.
- **Clases y métodos previstos:** `LoteTarjeta`, `EstadoLoteTarjeta`; `ServicioCliente.altaLote`; `ClienteRepositoryJDBC.insertarLote`.

**HU-21 · Consultar lotes y tarjetas**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** ver tarjetas por lote, por titular o sin asignar.
- **Condiciones:** se muestra la fecha de emisión y, si hay titular, la fecha de asignación.
- **Menú:** `M3 → 5. Consultar lotes y tarjetas`; elegir filtro.
- **Rechazos:** lote inexistente (mensaje claro).
- **Control:** Java presenta los datos; MySQL filtra con `WHERE`.
- **Clases y métodos previstos:** `LoteTarjeta`, `Tarjeta`; `ServicioCliente.consultarTarjetas`; `ClienteRepositoryJDBC.listarTarjetas`.

**HU-22 · Registrar tarjeta sin titular**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** dar de alta una tarjeta de un lote existente antes de entregarla a un cliente.
- **Condiciones:** número de tarjeta único, `fecha_emision` obligatoria, lote existente; la tarjeta queda sin titular y con `fecha_asignacion` nula. El aforo del lote se comprueba siempre por la misma vía de HU-23, sin un segundo método de inserción.
- **Menú:** `M3 → 6. Alta de tarjeta`; comprobar con `M3 → 5` (filtro «Sin asignar»).
- **Rechazos:** número repetido, lote inexistente, fecha de emisión ausente, fecha de asignación informada sin titular, lote agotado (HU-23).
- **Control:** Java bloquea el lote, valida la coherencia y el aforo, y escribe en una transacción; MySQL aplica `UNIQUE`, `FK`, `CHECK` y el bloqueo solicitado.
- **Clases y métodos previstos:** `Tarjeta`, `LoteTarjeta`; `ServicioCliente.altaTarjeta`, `validarAforoLote`; `ClienteRepositoryJDBC.insertarTarjeta`.

**HU-23 · No superar la cantidad del lote**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** que el sistema impida registrar más tarjetas de las recibidas en un lote.
- **Condiciones:** la única inserción de tarjetas (`ServicioCliente.altaTarjeta`) bloquea la fila del lote con `SELECT ... FOR UPDATE`, vuelve a contar las tarjetas ya registradas y permite la inserción solo si queda margen; todo en una transacción.
- **Menú:** `M3 → 6. Alta de tarjeta`; comprobar con `M3 → 5`: el lote nunca muestra más tarjetas que su cantidad.
- **Rechazos:** lote agotado, intentos simultáneos que juntos superen la cantidad del lote.
- **Control:** Java emite el bloqueo, revalida y decide; MySQL aplica el bloqueo solicitado, `FK` y `UNIQUE`.
- **Clases y métodos previstos:** `LoteTarjeta`, `Tarjeta`; `ServicioCliente.validarAforoLote` (invocado por `altaTarjeta`); `ClienteRepositoryJDBC.cargarLoteBloqueado`, `insertarTarjeta`.

**HU-24 · Asignar tarjeta a un cliente**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** entregar una tarjeta sin titular a un cliente registrado.
- **Condiciones:** el cliente no tiene otra tarjeta; la tarjeta no tiene titular; se registra `fecha_asignacion` no anterior a `fecha_emision` (el trigger exige titular y fecha de asignación a la vez).
- **Menú:** `M3 → 7. Asignar tarjeta`; comprobar con `M3 → 2`: el cliente muestra su tarjeta.
- **Rechazos:** cliente inexistente, cliente con tarjeta ya asignada, tarjeta con titular, titular sin fecha de asignación, fecha de asignación anterior a la emisión.
- **Control:** Java valida las reglas; MySQL aplica `UNIQUE` en titular, `FK` y el trigger de titular y fechas.
- **Clases y métodos previstos:** `Tarjeta`, `Cliente`; `ServicioCliente.asignarTarjeta`; `ClienteRepositoryJDBC.actualizarTarjeta`.

### Bloque 4 · Productos e historial de precios (HU-25 a HU-32)

**HU-25 · Alta de producto envasado**
- **Apartado:** La tienda y sus productos.
- **Quiero:** registrar un producto que se vende por unidades completas.
- **Condiciones:** referencia comercial única, descripción, precio > 0, formato del envase y estado `ACTIVO`/`RETIRADO`; sin precisión de pesada. Si se da de alta junto a su primer acuerdo de suministro, se hace en una sola operación según HU-71.
- **Menú:** `M4 → 1. Alta de producto`; elegir «Envasado»; comprobar con `M4 → 3. Consultar catálogo`.
- **Rechazos:** referencia repetida, precio ≤ 0, formato vacío, estado no permitido, precisión de pesada informada.
- **Control:** Java valida la modalidad; MySQL aplica `UNIQUE` y `CHECK` de modalidad, estado y coherencia.
- **Clases y métodos previstos:** `ProductoEnvasado`; `ServicioCatalogo.altaProducto`; `CatalogoRepositoryJDBC.insertarProducto`.

**HU-26 · Alta de producto a granel**
- **Apartado:** La tienda y sus productos.
- **Quiero:** registrar un producto que se vende por kilogramos.
- **Condiciones:** referencia única, descripción, precio > 0, precisión de pesada entre 0 y 3 y estado `ACTIVO`/`RETIRADO`; sin formato de envase. Si se da de alta junto a su primer acuerdo de suministro, se hace en una sola operación según HU-71.
- **Menú:** `M4 → 1. Alta de producto`; elegir «Granel»; comprobar con `M4 → 3. Consultar catálogo`.
- **Rechazos:** referencia repetida, precio ≤ 0, precisión fuera de 0–3, estado no permitido, formato de envase informado.
- **Control:** Java valida la modalidad; MySQL aplica `UNIQUE` y `CHECK` de modalidad, estado y coherencia.
- **Clases y métodos previstos:** `ProductoGranel`; `ServicioCatalogo.altaProducto`; `CatalogoRepositoryJDBC.insertarProducto`.

**HU-27 · Consultar catálogo**
- **Apartado:** La tienda y sus productos.
- **Quiero:** listar o buscar productos y ver su modalidad, precio vigente y estado.
- **Condiciones:** los productos retirados siguen siendo visibles para no perder trazabilidad de tickets antiguos.
- **Menú:** `M4 → 3. Consultar catálogo`; filtrar por referencia, descripción o estado.
- **Rechazos:** búsqueda sin coincidencias (mensaje claro).
- **Control:** Java muestra los datos; MySQL consulta la tabla `PRODUCTO`.
- **Clases y métodos previstos:** `Producto`, `ProductoEnvasado`, `ProductoGranel`; `ServicioCatalogo.consultar`; `CatalogoRepositoryJDBC.listar`.

**HU-28 · Cambiar descripción o estado sin tocar el precio**
- **Apartado:** La tienda y sus productos y «El registro automático de cambios de precio».
- **Quiero:** corregir la descripción o retirar un producto sin crear una entrada en el historial de precios.
- **Condiciones:** el precio no cambia; el trigger solo actúa si cambia `precio_venta`.
- **Menú:** `M4 → 2. Modificar producto`; comprobar con `M4 → 4. Consultar historial de precios`: no aparece ninguna fila nueva.
- **Rechazos:** producto inexistente, intentar cambiar la modalidad (`ENVASADO`/`GRANEL`), descripción vacía o estado fuera de `ACTIVO`/`RETIRADO`. No se rechaza precio aquí porque esta operación no lo modifica.
- **Control:** Java envía solo los cambios de descripción/estado, sin tocar `precio_venta`; MySQL no inserta historial si el precio no cambia (trigger `AFTER UPDATE`).
- **Clases y métodos previstos:** `Producto`; `ServicioCatalogo.modificarDatos`; `CatalogoRepositoryJDBC.actualizarDatos`.

**HU-29 · Cambiar precio y generar historial**
- **Apartado:** El registro automático de cambios de precio.
- **Quiero:** cambiar el precio de venta y que MySQL guarde automáticamente el cambio.
- **Condiciones:** el historial registra producto, precio anterior, precio nuevo y fecha y hora; el alta del producto y guardar el mismo precio no generan entrada. Java no inserta en el historial. El historial no admite edición ni borrado: se comprueba que la aplicación no ofrece esa opción y que un `UPDATE`/`DELETE` ordinario sobre `HISTORIAL_PRECIO` es rechazado por los triggers (HU-30, HU-69).
- **Menú:** `M4 → 2. Modificar producto` (cambiar precio); comprobar con `M4 → 4. Consultar historial de precios` y con la herramienta SQL (HU-69).
- **Rechazos:** precio ≤ 0, producto inexistente.
- **Control:** MySQL trigger `AFTER UPDATE` y triggers de protección del historial; Java valida el precio y solo consulta el historial.
- **Clases y métodos previstos:** `Producto`, `HistorialPrecio`; `ServicioCatalogo.cambiarPrecio`; `CatalogoRepositoryJDBC.actualizarPrecio`, `listarHistorial`.

**HU-30 · Consultar y proteger el historial de precios**
- **Apartado:** El registro automático de cambios de precio.
- **Quiero:** consultar cuándo cambió cada precio y asegurar que nadie edita ni borra esas filas por el menú.
- **Condiciones:** el menú ofrece solo lectura; los triggers de MySQL rechazan `UPDATE` y `DELETE` ordinarios sobre el historial.
- **Menú:** `M4 → 4. Consultar historial de precios` (solo consulta).
- **Rechazos:** cualquier intento de modificar o borrar entradas históricas desde la aplicación o desde SQL.
- **Control:** Java no ofrece escritura; MySQL protege la tabla con triggers.
- **Clases y métodos previstos:** `HistorialPrecio`; `ServicioCatalogo.consultarHistorial`; `CatalogoRepositoryJDBC.listarHistorial`.

**HU-31 · Validar cantidad y calcular importe según modalidad**
- **Apartado:** La tienda y sus productos.
- **Quiero:** que el programa acepte cantidades según la modalidad y calcule el importe con el mismo criterio.
- **Condiciones:** enteras positivas para envasados; decimales con precisión ≤ la configurada para granel; importe = cantidad × precio, redondeado a 2 decimales con `HALF_UP`.
- **Menú:** `M7 → 2. Añadir línea`: introducir `1,5` en un envasado (rechazo) y `0,125` kg en un granel de precisión 3 (aceptación); ver el importe.
- **Rechazos:** `1,5` unidades en envasado, `0,1256` kg con precisión 3, cantidad ≤ 0, precio ≤ 0.
- **Control:** Java `ProductoEnvasado`, `ProductoGranel` y `Producto.calcularImporte` validan y calculan con una sola implementación, compartida por HU-45 y HU-46; MySQL solo comprueba positividad y escala máxima de la columna `DECIMAL(10,3)`, no la modalidad.
- **Clases y métodos previstos:** `Producto.calcularImporte`, `ValidacionDominio`; `ServicioVenta.añadirLinea`.

**HU-32 · Precio histórico y reversión del historial**
- **Apartado:** El registro automático de cambios de precio y «Las ventas y sus pagos».
- **Quiero:** comprobar que un cambio de precio deshecho no deja rastro y que un ticket antiguo conserva el precio cobrado.
- **Condiciones:** un cambio de precio dentro de una transacción con `ROLLBACK` revierte precio y fila de historial; las líneas de venta guardan su precio unitario aplicado. Se comprueba que el ticket antiguo conserva `LINEA_VENTA.precio_unitario` e `importe` aunque el catálogo haya cambiado (no se recalcula con el precio vigente; no es una entrada del menú).
- **Menú:** `M11 → 3. Comprobar trigger y rollback`, y `M7 → 5. Consultar ticket` de una venta anterior al cambio.
- **Rechazos:** entrada de historial tras `ROLLBACK`, alteración del precio cobrado en un ticket antiguo.
- **Control:** InnoDB revierte el trigger con la transacción; Java carga el precio cobrado desde `LINEA_VENTA` y no lo recalcula.
- **Clases y métodos previstos:** `LineaVenta`, `HistorialPrecio`; `ServicioCatalogo.comprobarRollback`; `VentaRepositoryJDBC.consultarTicket`.

### Bloque 5 · Proveedores y acuerdos (HU-33 a HU-38)

**HU-33 · Alta conjunta de proveedor y acuerdo**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** dar de alta un proveedor junto con su primer acuerdo de suministro en una sola operación.
- **Condiciones:** código interno único, identificación fiscal, razón social y contacto; acuerdo con producto existente, referencia del proveedor, precio de compra > 0 y plazo ≥ 0. Todo se confirma junto o nada.
- **Menú:** `M5 → 1. Alta conjunta de proveedor`; comprobar con `M5 → 3. Consultar acuerdos`.
- **Rechazos:** proveedor sin acuerdo, código o identificación fiscal repetidos, producto inexistente o retirado, pareja proveedor-producto repetida, precio ≤ 0, plazo < 0, fallo en el acuerdo (nada queda guardado).
- **Control:** Java agrupa y valida en una transacción; MySQL aplica `UNIQUE`, `FK` y `CHECK`.
- **Clases y métodos previstos:** `Proveedor`, `AcuerdoSuministro`; `ServicioProveedor.altaConjunta`; `ProveedorRepositoryJDBC.insertarConAcuerdo`.

**HU-34 · Consultar proveedores, productos y acuerdos**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** ver qué proveedor suministra cada producto y con qué condiciones.
- **Condiciones:** un proveedor puede suministrar varios productos y un producto tener varios proveedores; no aparecen proveedores ni productos aislados.
- **Menú:** `M5 → 3. Consultar acuerdos`; filtrar por proveedor o por producto.
- **Rechazos:** filtro sin resultados (mensaje claro).
- **Control:** Java presenta las relaciones; MySQL consulta con `JOIN`.
- **Clases y métodos previstos:** `Proveedor`, `AcuerdoSuministro`; `ServicioProveedor.consultar`; `ProveedorRepositoryJDBC.listarAcuerdos`.

**HU-35 · Modificar un acuerdo**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** cambiar la referencia del proveedor, el precio de compra o el plazo de entrega de un acuerdo.
- **Condiciones:** precio > 0 y plazo ≥ 0; la pareja proveedor-producto no se modifica en esta operación (es la clave del acuerdo).
- **Menú:** `M5 → 2. Modificar acuerdo`; comprobar con `M5 → 3`.
- **Rechazos:** acuerdo inexistente, precio ≤ 0, plazo < 0.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` y `CHECK`.
- **Clases y métodos previstos:** `AcuerdoSuministro`; `ServicioProveedor.modificarAcuerdo`; `ProveedorRepositoryJDBC.actualizarAcuerdo`.

**HU-36 · Añadir otro acuerdo a un proveedor o producto**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** ampliar las relaciones de suministro sin duplicar acuerdos registrados.
- **Condiciones:** proveedor y producto existentes; cada pareja proveedor-producto aparece una sola vez (`ACUERDO_SUMINISTRO` no tiene fecha ni estado de vigencia); precio > 0 y plazo ≥ 0.
- **Menú:** `M5 → 4. Añadir acuerdo`; comprobar con `M5 → 3`.
- **Rechazos:** pareja ya registrada, proveedor o producto inexistente o retirado, precio ≤ 0, plazo < 0.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` y `FK`.
- **Clases y métodos previstos:** `AcuerdoSuministro`; `ServicioProveedor.altaAcuerdo`; `ProveedorRepositoryJDBC.insertarAcuerdo`.

**HU-37 · Baja de acuerdo sin aislar a nadie**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** retirar un acuerdo, pero impedir que un proveedor o un producto se queden sin ninguno.
- **Condiciones:** se bloquean los dos padres, se cuentan los acuerdos restantes y se borra en la misma transacción solo si cada uno conserva al menos uno.
- **Menú:** `M5 → 5. Dar de baja acuerdo`; comprobar con `M5 → 3`: proveedor y producto siguen teniendo acuerdo.
- **Rechazos:** borrar el último acuerdo del proveedor o del producto, acuerdo inexistente.
- **Control:** Java emite `SELECT ... FOR UPDATE` sobre proveedor y producto, vuelve a contar y decide en la transacción; MySQL aplica el bloqueo solicitado y `RESTRICT`.
- **Clases y métodos previstos:** `AcuerdoSuministro`; `ServicioProveedor.bajaAcuerdoProtegida`; `ProveedorRepositoryJDBC.eliminarAcuerdoProtegido`.

**HU-38 · Proteger proveedor y producto retirado frente a bajas**
- **Apartado:** Los proveedores del catálogo y «La tienda y sus productos».
- **Quiero:** impedir borrar un proveedor o un producto retirado mientras rompería la trazabilidad o dejaría acuerdos sin referencia.
- **Condiciones:** Fase 1:73 obliga a todo proveedor y a todo producto retirado a conservar al menos un acuerdo, y HU-37 prohíbe borrar el último acuerdo; por tanto, la baja física de un proveedor o de un producto con acuerdos no es alcanzable y se rechaza explícitamente. Tampoco se borra nada que esté en líneas de venta o devoluciones. El producto retirado se conserva como `RETIRADO` para los tickets antiguos.
- **Menú:** `M5 → 6. Intentar baja de proveedor/producto`; comprobar con `M4 → 3` y `M5 → 3` que siguen presentes con su acuerdo.
- **Rechazos:** proveedor con acuerdos registrados, producto con acuerdos registrados, producto con ventas o devoluciones, producto sin acuerdo de referencia.
- **Control:** Java comprueba dependencias antes de intentar el borrado y muestra el motivo del rechazo; MySQL aplica `RESTRICT` en las FKs.
- **Clases y métodos previstos:** `Proveedor`, `Producto`; `ServicioProveedor.validarBaja`, `ServicioCatalogo.validarBaja`; `ProveedorRepositoryJDBC`, `CatalogoRepositoryJDBC`.

### Bloque 6 · Campañas e inscripciones (HU-39 a HU-43)

**HU-39 · Alta de campaña**
- **Apartado:** Las campañas promocionales.
- **Quiero:** registrar una campaña con código único, nombre, descripción y fechas.
- **Condiciones:** código único, nombre, descripción opcional, fecha de fin no anterior a la de inicio; puede crearse sin inscritos.
- **Menú:** `M6 → 1. Alta de campaña`; comprobar con `M6 → 2. Consultar campañas`.
- **Rechazos:** código repetido, nombre vacío, fecha de fin anterior a la de inicio.
- **Control:** Java valida con `ServicioCampana.validar` (única implementación, compartida con HU-43); MySQL aplica `UNIQUE`, `NOT NULL` y `CHECK`.
- **Clases y métodos previstos:** `Campana`; `ServicioCampana.alta`; `CampanaRepositoryJDBC.insertar`.

**HU-40 · Consultar campañas**
- **Apartado:** Las campañas promocionales.
- **Quiero:** listar campañas y ver cuántos inscritos tiene cada una.
- **Condiciones:** se muestra una campaña sin inscritos y otra con varios.
- **Menú:** `M6 → 2. Consultar campañas`.
- **Rechazos:** filtro sin resultados (mensaje claro).
- **Control:** Java presenta los datos; MySQL cuenta inscripciones.
- **Clases y métodos previstos:** `Campana`; `ServicioCampana.consultar`; `CampanaRepositoryJDBC.listarConRecuento`.

**HU-41 · Inscribir cliente en campaña**
- **Apartado:** Las campañas promocionales.
- **Quiero:** apuntar un cliente registrado a una campaña y guardar la fecha de inscripción.
- **Condiciones:** basta con que el cliente esté registrado; no necesita tarjeta; no se permite inscribir dos veces al mismo cliente en la misma campaña.
- **Menú:** `M6 → 3. Inscribir cliente`; comprobar con `M6 → 4. Consultar inscripciones`.
- **Rechazos:** cliente inexistente, campaña inexistente, inscripción repetida, cliente anónimo.
- **Control:** Java valida la existencia; MySQL aplica `FK` y `UNIQUE` de pareja.
- **Clases y métodos previstos:** `InscripcionCampana`; `ServicioCampana.inscribir`; `CampanaRepositoryJDBC.insertarInscripcion`.

**HU-42 · Consultar inscripciones en ambos sentidos**
- **Apartado:** Las campañas promocionales.
- **Quiero:** ver los inscritos de una campaña y las campañas de un cliente.
- **Condiciones:** un cliente puede estar en varias campañas y una campaña puede tener muchos inscritos.
- **Menú:** `M6 → 4. Consultar inscripciones`; elegir «Por campaña» o «Por cliente».
- **Rechazos:** cliente o campaña inexistente (mensaje claro).
- **Control:** Java presenta ambas listas; MySQL filtra por clave.
- **Clases y métodos previstos:** `InscripcionCampana`; `ServicioCampana.consultarInscripciones`; `CampanaRepositoryJDBC.listarInscripciones`.

**HU-43 · Mensajes de rechazo de campañas e inscripciones**
- **Apartado:** Las campañas promocionales.
- **Quiero:** recibir un mensaje claro cuando una inscripción o una campaña no cumple las reglas ya definidas en HU-39 y HU-41, sin duplicar la lógica de validación.
- **Condiciones:** los mensajes indican la regla incumplida y no dejan datos a medias; `ServicioCampana.validar` es la única implementación para ambas operaciones.
- **Menú:** `M6 → 1` y `M6 → 3`, con los casos inválidos; comprobar con `M6 → 2` y `M6 → 4` que no se añadió nada.
- **Rechazos:** los enumerados en HU-39 (fechas invertidas, código repetido, nombre vacío) y HU-41 (cliente sin registro, campaña inexistente, inscripción duplicada); no se añade ninguna regla nueva.
- **Control:** Java reutiliza las validaciones de HU-39 y HU-41 antes de escribir; MySQL bloquea con `UNIQUE`, `FK` y `CHECK`.
- **Clases y métodos previstos:** `Campana`, `InscripcionCampana`; `ServicioCampana.validar`; `CampanaRepositoryJDBC`.

### Bloque 7 · Ventas, líneas y cobros (HU-44 a HU-52)

**HU-44 · Preparar una venta**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** empezar una venta en una estación, con un empleado y un cliente opcional.
- **Condiciones:** estación y empleado existentes; el cliente puede faltar (compra anónima). El carrito en `PREPARACION` vive solo en memoria: si se abandona o se cierra la ejecución se descarta y no se inserta ninguna fila en `VENTA`; la venta se registra al confirmar (HU-48).
- **Menú:** `M7 → 1. Preparar venta`; elegir estación, empleado y «Anónima» o código de cliente.
- **Rechazos:** estación o empleado inexistente, cliente inexistente, intentar confirmar un carrito vacío (HU-48).
- **Control:** Java mantiene el carrito en memoria; MySQL solo recibe la venta al confirmarla.
- **Clases y métodos previstos:** `Venta`, `EstadoVenta`; `ServicioVenta.preparar`; `VentaRepositoryJDBC`.

**HU-45 · Añadir línea de producto envasado**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** añadir un producto envasado al carrito por unidades completas.
- **Condiciones:** cantidad entera positiva; se guarda el precio aplicado del catálogo y el importe calculado; número de orden único dentro del ticket; el producto debe estar `ACTIVO`, no `RETIRADO`.
- **Menú:** `M7 → 2. Añadir línea`; comprobar el importe en `M7 → 4. Ver carrito`.
- **Rechazos:** cantidad `1,5`, cantidad ≤ 0, número de línea repetido, producto inexistente o `RETIRADO`.
- **Control:** Java `ProductoEnvasado` y `Producto.calcularImporte` validan y calculan (misma implementación que HU-31); MySQL aplica `CHECK` de positividad e importe, `FK` y `UNIQUE`, sin consultar la modalidad.
- **Clases y métodos previstos:** `LineaVenta`, `ProductoEnvasado`; `ServicioVenta.añadirLinea`.

**HU-46 · Añadir línea de producto a granel**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** añadir un producto a granel con cantidad decimal y ver su importe.
- **Condiciones:** cantidad decimal con escala (número de decimales) ≤ la precisión de pesada del producto, sin tope de cantidad; precio aplicado e importe redondeados a 2 decimales con `HALF_UP`; número de orden único; producto `ACTIVO`, no `RETIRADO`.
- **Menú:** `M7 → 2. Añadir línea`; comprobar en `M7 → 4. Ver carrito`.
- **Rechazos:** cantidad con más decimales de los admitidos (por ejemplo `0,1256` con precisión 3), cantidad ≤ 0, número de línea repetido, producto inexistente o `RETIRADO`.
- **Control:** Java `ProductoGranel` y `Producto.calcularImporte` validan y calculan (misma implementación que HU-31); MySQL aplica `CHECK` de positividad e importe, `FK` y `UNIQUE`, sin consultar la modalidad.
- **Clases y métodos previstos:** `LineaVenta`, `ProductoGranel`; `ServicioVenta.añadirLinea`.

**HU-47 · Revisar carrito y total**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** ver todas las líneas del carrito y el total antes de confirmar.
- **Condiciones:** el total es la suma de los importes de las líneas; el carrito vacío no se puede confirmar.
- **Menú:** `M7 → 4. Ver carrito`.
- **Rechazos:** carrito vacío al intentar confirmar (toda línea del carrito se ha creado con el importe calculado por `Producto.calcularImporte`).
- **Control:** Java calcula el total desde las líneas con `Venta.confirmar`; MySQL aplica `CHECK` de importe y `FK`.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`; `ServicioVenta.resumenCarrito`.

**HU-48 · Confirmar venta con líneas y total correcto**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** registrar la venta con todas sus líneas y su total en una sola transacción.
- **Condiciones:** al menos una línea; el total se calcula en Java como suma de los importes de línea (`Venta.confirmar`) y se guarda en `VENTA.importe_total`; la referencia del ticket se compone con la serie de `CONFIGURACION_FACTURACION` y su número. **Decisión D1 pendiente de aprobación** (mecanismo de numeración, ver `docs/MEMORIA_FASE2.md` §8): la propuesta es bloquear la fila de configuración con `SELECT ... FOR UPDATE`, leer `siguiente_numero`, generar `serie + '-' + número` (formato como el dato semilla `T-2026-0001`), insertar la venta y actualizar `siguiente_numero = siguiente_numero + 1` en la misma transacción.
- **Menú:** `M7 → 3. Confirmar venta`; comprobar con `M7 → 5. Consultar ticket`: estado `CONFIRMADA`, referencia generada y total correcto.
- **Rechazos:** carrito vacío, estación sin configuración de facturación, referencia duplicada (`UNIQUE`), fallo al insertar una línea o al numerar (se revierte todo y no queda venta, líneas ni número consumido). El «total no coincidente» no es una entrada del menú: el usuario no teclea el total; la coherencia la garantizan el cálculo de Java y `ck_linea_importe`, y el fallo inducido se demuestra en HU-70.
- **Control:** Java coordina la transacción, bloquea configuración/cabecera y calcula el total; MySQL aplica `FK`, `UNIQUE`, `CHECK` y el bloqueo solicitado.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`, `ConfiguracionFacturacion`; `ServicioVenta.confirmar`; `VentaRepositoryJDBC.confirmarTransaccional`, `obtenerSiguienteReferencia`.

**HU-49 · Registrar un pago de la venta**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** registrar un cobro en efectivo o con tarjeta para una venta confirmada.
- **Condiciones:** importe > 0, medio `EFECTIVO`/`TARJETA`/`OTRO`, fecha y hora; se permiten pagos parciales. Antes de insertar, el servicio bloquea la venta con `SELECT ... FOR UPDATE`, suma los pagos existentes y rechaza el pago si el nuevo acumulado supera el total (misma regla que `Venta.agregarPago`, `Venta.java:84-86`); así dos pagos simultáneos no pueden sobrepasar el total.
- **Menú:** `M7 → 6. Registrar pago`; comprobar con `M7 → 5. Consultar ticket`: aparece el pago y el cobrado acumulado.
- **Rechazos:** venta inexistente, importe ≤ 0, medio no permitido, pago sobre venta `PAGADA`, pago que haría superar el total, venta en `PREPARACION` (aún no confirmada).
- **Control:** Java bloquea la venta, suma y decide en la transacción; MySQL aplica `FK`, `CHECK` de importe/medio y el bloqueo solicitado.
- **Clases y métodos previstos:** `PagoVenta`, `MedioPago`; `ServicioVenta.registrarPago`; `VentaRepositoryJDBC.cargarVentaBloqueada`, `insertarPago`.

**HU-50 · Marcar venta como pagada solo con el total exacto**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** cerrar el cobro de una venta solo cuando la suma de pagos coincide exactamente con su total.
- **Condiciones:** se bloquea la fila de la venta, se suman los pagos y se cambia el estado de `CONFIRMADA` a `PAGADA` solo si la suma es exactamente igual al total; permite uno o varios pagos. La suma superior ya se rechaza al registrar cada pago (HU-49); esta acción solo decide el cambio de estado.
- **Menú:** `M7 → 7. Marcar como pagada`; comprobar con `M7 → 5`: estado `PAGADA` y «Cobrado = Total».
- **Rechazos:** suma inferior al total (incluida venta sin pagos), venta ya `PAGADA`, venta en `PREPARACION`, dos cierres simultáneos (el bloqueo serializa el segundo, que relee el estado y la suma).
- **Control:** Java suma y decide bajo bloqueo en la misma transacción; MySQL aplica `CHECK` de estado y el bloqueo solicitado.
- **Clases y métodos previstos:** `Venta`, `PagoVenta`; `ServicioVenta.marcarPagada`; `VentaRepositoryJDBC.marcarPagadaBloqueada`.

**HU-51 · Consultar ticket por referencia**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** localizar un ticket por su referencia o por cliente y rango de fechas, y ver líneas, precios cobrados, pagos y devoluciones.
- **Condiciones:** cada línea muestra el precio aplicado en su momento; un cambio posterior del catálogo no altera el ticket. La reconstrucción usa varias consultas ordenadas (venta, líneas, pagos, devoluciones) y cachés `Map<Integer, T>` por ID técnico para evitar el producto cartesiano de un `JOIN` múltiple y no duplicar objetos; las líneas y pagos históricos se cargan con constructores/métodos de carga que no recalculan totales (Q6).
- **Menú:** `M7 → 5. Consultar ticket`; elegir «Por referencia» o «Por cliente y fechas».
- **Rechazos:** referencia inexistente o cliente/fechas sin tickets (mensaje claro).
- **Control:** Java reconstruye el grafo y respeta los importes y precios cobrados; MySQL devuelve filas de cada tabla con `WHERE` parametrizado y `ORDER BY id`.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`, `PagoVenta`, `Devolucion`; `ServicioVenta.consultarTicket`, `buscarTickets`; `VentaRepositoryJDBC.leerTicketCompleto`.

**HU-52 · Proteger líneas y ventas cerradas**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** impedir cambios de líneas o borrados una vez confirmada o pagada la venta.
- **Condiciones:** las líneas solo se editan antes de confirmar; cualquier borrado respeta las FKs de pagos y devoluciones.
- **Menú:** `M7 → 8. Modificar o borrar venta` (solo permitido en preparación); comprobar con `M7 → 5`.
- **Rechazos:** añadir o quitar líneas en venta `CONFIRMADA` o `PAGADA`, borrar venta con pagos o devoluciones.
- **Control:** Java comprueba el estado con bloqueo de cabecera; MySQL aplica `RESTRICT`.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`; `ServicioVenta.modificarPreparacion`, `ServicioVenta.baja`; `VentaRepositoryJDBC`.

### Bloque 8 · Devoluciones (HU-53 a HU-59)

**HU-53 · Localizar ticket y línea para devolver**
- **Apartado:** Las devoluciones.
- **Quiero:** encontrar el ticket pagado y elegir la línea concreta sobre la que voy a devolver.
- **Condiciones:** la venta debe estar `PAGADA`; se muestran las líneas con cantidad comprada, ya devuelta y pendiente. Esta consulta es de solo lectura: el bloqueo de concurrencia se toma al registrar (HU-54/55/59), no al localizar.
- **Menú:** `M8 → 1. Registrar devolución`; buscar por referencia de ticket y elegir línea.
- **Rechazos:** ticket inexistente, venta no pagada, línea inexistente.
- **Control:** Java carga venta, líneas y devoluciones previas con consultas ordenadas y `Map<Integer, T>`; MySQL filtra por referencia.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`, `Devolucion`; `ServicioDevolucion.consultarParaDevolucion`; `DevolucionRepositoryJDBC.cargarTicketDevoluciones`.

**HU-54 · Devolver producto envasado**
- **Apartado:** Las devoluciones.
- **Quiero:** devolver unidades completas de una línea pagada y registrar el importe a reintegrar.
- **Condiciones:** cantidad entera positiva ≤ pendiente; el reintegro se calcula con el **algoritmo acumulado único** de `LineaVenta.registrarDevolucion` (`LineaVenta.java:61-77`): cantidad acumulada = devuelto previo + nuevo (si supera la comprada se rechaza); importe acumulado = importe de línea si se devuelve todo, si no `round(importe × cantidadAcumulada / cantidadComprada, 2, HALF_UP)`; reintegro de esta devolución = importe acumulado − importe ya reintegrado. Se guardan motivo, empleado, fecha/hora y apto para revender.
- **Menú:** `M8 → 1. Registrar devolución`; comprobar con `M8 → 2. Consultar devoluciones` y con `M7 → 5` (el ticket muestra sus devoluciones).
- **Rechazos:** cantidad `1,5`, cantidad mayor que la pendiente, venta no pagada, motivo vacío.
- **Control:** `ServicioDevolucion.registrar` es la única entrada; bloquea venta y línea, reconstruye las devoluciones previas, ejecuta la regla del dominio y persiste en la misma transacción. MySQL aplica `CHECK` de fila, `FK` y el bloqueo solicitado.
- **Clases y métodos previstos:** `LineaVenta.registrarDevolucion`, `Devolucion`; `ServicioDevolucion.registrar`; `DevolucionRepositoryJDBC.cargarLineaBloqueada`, `insertar`.

**HU-55 · Devolver producto a granel**
- **Apartado:** Las devoluciones.
- **Quiero:** devolver una cantidad decimal de un producto a granel respetando su escala.
- **Condiciones:** la cantidad tiene escala (decimales) ≤ precisión de pesada del producto y es ≤ la pendiente; el reintegro usa exactamente el mismo algoritmo acumulado de HU-54 con `HALF_UP`; se registra si es apto para revender (no implica volverlo al dispensador).
- **Menú:** `M8 → 1. Registrar devolución`; comprobar con `M8 → 2`.
- **Rechazos:** `0,1256` kg con precisión 3, cantidad que supera la pendiente, venta no pagada, motivo vacío.
- **Control:** la modalidad la valida `ProductoGranel.validarCantidad` dentro de la misma regla de dominio; el servicio y el repositorio son los mismos de HU-54; MySQL solo aplica `CHECK` de positividad y escala de columna.
- **Clases y métodos previstos:** `LineaVenta.registrarDevolucion`, `ProductoGranel`, `Devolucion`; `ServicioDevolucion.registrar`; `DevolucionRepositoryJDBC.insertar`.

**HU-56 · Devoluciones parciales sucesivas**
- **Apartado:** Las devoluciones.
- **Quiero:** hacer varias devoluciones parciales de la misma línea sin borrar ni modificar la línea original.
- **Condiciones:** cada devolución nueva se suma a las anteriores con el algoritmo de HU-54; la línea conserva su cantidad y su precio originales; el total reintegrado acumulado nunca supera el importe de la línea.
- **Menú:** `M8 → 1` dos veces sobre la misma línea; comprobar con `M8 → 2` y `M7 → 5`: la línea sigue intacta y aparecen las dos devoluciones.
- **Rechazos:** nueva devolución que supere la cantidad comprada o cuyo reintegro acumulado supere el importe de la línea, intento de modificar la línea original tras una devolución.
- **Control:** Java acumula cantidades e importes bajo el mismo bloqueo de venta/línea; MySQL conserva el historial de devoluciones y aplica `CHECK` y `FK`.
- **Clases y métodos previstos:** `LineaVenta`, `Devolucion`; `ServicioDevolucion.registrar`; `DevolucionRepositoryJDBC.insertar`.

**HU-57 · Consultar devoluciones y total reintegrado**
- **Apartado:** Las devoluciones.
- **Quiero:** ver todas las devoluciones de un ticket o de una línea y cuánto se ha reintegrado en total.
- **Condiciones:** el total reintegrado es la suma de `DEVOLUCION.importe_reintegrado` ya guardado (no se recalcula) y nunca supera el importe original de la línea; el reintegro aparece separado de los pagos recibidos.
- **Menú:** `M8 → 2. Consultar devoluciones`; filtrar por referencia de ticket, línea o rango de fechas.
- **Rechazos:** ticket inexistente (mensaje claro).
- **Control:** Java suma los importes leídos; MySQL consulta la tabla `DEVOLUCION` con `WHERE` parametrizado.
- **Clases y métodos previstos:** `Devolucion`, `LineaVenta`; `ServicioDevolucion.consultar`; `DevolucionRepositoryJDBC.listarPorTicket`.

**HU-58 · Rechazar devoluciones no permitidas**
- **Apartado:** Las devoluciones.
- **Quiero:** recibir un rechazo claro cuando la devolución incumple la política comercial.
- **Condiciones:** todas las validaciones (estado `PAGADA`, modalidad y escala, cantidad pendiente, importe acumulado y motivo) son pasos internos de la única operación `ServicioDevolucion.registrar`; no existe un método `validar` alternativo que implemente otra versión de la regla.
- **Menú:** `M8 → 1` con los casos inválidos; comprobar con `M8 → 2` que no se guardó nada.
- **Rechazos:** venta `CONFIRMADA` sin pagar, ticket inexistente, más unidades de las pendientes, escala no permitida, motivo vacío, reintegro acumulado mayor que el importe de la línea.
- **Control:** Java valida dentro de la transacción antes de insertar; MySQL rechaza filas que incumplan `CHECK`/`FK` y la transacción revierte.
- **Clases y métodos previstos:** `ServicioDevolucion.registrar` (con validación interna en `LineaVenta.registrarDevolucion`); `DevolucionRepositoryJDBC`.

**HU-59 · Devoluciones simultáneas desde dos ejecuciones**
- **Apartado:** Las devoluciones («Su implementación completa… considerando operaciones simultáneas»).
- **Quiero:** comprobar que dos devoluciones lanzadas a la vez no superan lo pendiente de una misma línea.
- **Condiciones:** las dos ejecuciones usan el mismo `ServicioDevolucion.registrar` de HU-54 (no un método paralelo). Cada transacción bloquea primero la fila de `VENTA` y después la de `LINEA_VENTA` con `SELECT ... FOR UPDATE` en orden fijo (venta → línea), reconstruye las devoluciones previas, ejecuta el algoritmo acumulado y solo inserta y confirma si cabe; la segunda espera el bloqueo y, al releer, se rechaza o ajusta sin exceder el pendiente.
- **Menú:** abrir dos ejecuciones de la aplicación contra `gasolinera_verificacion`, elegir la misma línea y cantidades que por separado serían válidas pero juntas exceden el pendiente; comprobar con `M8 → 2` el total devuelto.
- **Rechazos:** la operación que, tras esperar el bloqueo y releer, excede el límite; no quedan filas duplicadas, cantidades ni importes incorrectos.
- **Control:** Java emite los bloqueos y revalida dentro de la transacción; MySQL aplica los bloqueos de fila y los `CHECK`.
- **Clases y métodos previstos:** `ServicioDevolucion.registrar`; `DevolucionRepositoryJDBC.bloquearVentaYLinea`, `cargarDevolucionesDeLinea`, `insertar`.

### Bloque 9 · Incidencias (HU-60 a HU-63)

**HU-60 · Abrir incidencia**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** registrar una incidencia en una estación, aunque todavía no se sepa quién la atenderá.
- **Condiciones:** referencia única, descripción, fecha y hora de apertura y estado inicial `ABIERTA`; los estados permitidos son `ABIERTA`, `EN_CURSO` y `CERRADA`; el responsable puede quedar vacío.
- **Menú:** `M9 → 1. Abrir incidencia`; comprobar con `M9 → 4. Consultar incidencias`.
- **Rechazos:** referencia repetida, estación inexistente, descripción vacía, estado fuera de los tres permitidos.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE`, `FK` y `ck_incidencia_estado`.
- **Clases y métodos previstos:** `Incidencia`, `EstadoIncidencia`; `ServicioIncidencia.abrir`; `IncidenciaRepositoryJDBC.insertar`.

**HU-61 · Asignar o cambiar responsable**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** asignar un empleado a una incidencia o cambiar el responsable actual.
- **Condiciones:** la tabla tiene una sola columna `id_empleado`, así que una incidencia tiene como mucho un responsable y reasignar sustituye al anterior (no existe el caso de «dos responsables a la vez»); un empleado puede ser responsable de varias incidencias. El borrado de un empleado responsable deja `id_empleado = NULL` por `ON DELETE SET NULL` (la baja de empleado se trata en HU-73).
- **Menú:** `M9 → 2. Asignar responsable`; comprobar con `M9 → 4`.
- **Rechazos:** incidencia o empleado inexistente.
- **Control:** Java valida la existencia dentro de la transacción; MySQL aplica `FK` y `ON DELETE SET NULL`.
- **Clases y métodos previstos:** `Incidencia`, `Empleado`; `ServicioIncidencia.asignarResponsable`; `IncidenciaRepositoryJDBC.actualizarResponsable`.

**HU-62 · Cambiar estado y consultar incidencias**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** actualizar el estado de una incidencia y listarlas por estación, responsable o estado.
- **Condiciones:** el estado es uno de `ABIERTA`, `EN_CURSO`, `CERRADA` (el enunciado no define una matriz de transiciones obligatoria; el dominio actual `Incidencia` es inmutable y el cambio se implementará en el servicio/repositorio); se ve una incidencia sin asignar y un empleado con varias; los filtros por estación, responsable y estado son exactos.
- **Menú:** `M9 → 3. Cambiar estado` y `M9 → 4. Consultar incidencias`.
- **Rechazos:** estado fuera de los tres permitidos, incidencia inexistente.
- **Control:** Java valida el estado del enum; MySQL aplica `CHECK` y `FK`.
- **Clases y métodos previstos:** `Incidencia`; `ServicioIncidencia.cambiarEstado`, `consultar`; `IncidenciaRepositoryJDBC.actualizarEstado`, `listar`.

**HU-63 · Separar incidencia, supervisor y función**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** que el responsable de una incidencia no se confunda con el supervisor ni con la función del empleado.
- **Condiciones:** cada dato se guarda en su propia relación (`INCIDENCIA.id_empleado`, `EMPLEADO.id_supervisor`, `ASIGNACION_FUNCION`) y se muestra en bloques separados; la supervisión y las funciones no sustituyen al responsable de la incidencia.
- **Menú:** `M9 → 4. Consultar incidencias` y `M2 → 2. Consultar empleados`.
- **Rechazos:** asignar como responsable a un empleado inexistente (FK); la confusión entre responsable, supervisor y función se comprueba visualmente en la consulta, no es una entrada de rechazo del menú.
- **Control:** Java muestra tres bloques distintos cargados de sus tablas; MySQL mantiene columnas y FKs independientes.
- **Clases y métodos previstos:** `Incidencia`, `Empleado`; `ServicioIncidencia.consultarDetalle`; `IncidenciaRepositoryJDBC.listarConDetalle`.

### Bloque 10 · Compatibilidad con CSV, JSON y `Pagos` (HU-64 a HU-66)

**HU-64 · Conservar clientes en CSV y JSON**
- **Apartado:** El encargo de Fase 1 («La aplicación anterior… conserva información en CSV y JSON»).
- **Quiero:** seguir dando de alta, listando y buscando clientes en CSV y JSON como antes.
- **Condiciones:** se mantienen `gasolinera.model.Clientes`, `ClienteRepository` y los archivos reales `src/src/clientes.csv` (2 clientes: IDs 1 y 2) y `src/src/clientesJson.json` (los mismos 2). El modo CSV/JSON sigue usando `GestionClientes` y los archivos, sin pasar por MySQL.
- **Menú:** `M10 → 1. Modo CSV/JSON` → opciones 1, 2 y 3 del menú heredado.
- **Rechazos:** nombre/teléfono/matrícula obligatorios vacíos, matrícula duplicada, ID de cliente inexistente al modificar, archivo JSON inválido (los mismos que en Fase 1, cubiertos por `PersistenceIntegrationTest`).
- **Control:** Java conserva los servicios y repositorios antiguos sin reinterpretar registros; MySQL no sustituye a CSV ni JSON ni recibe estos datos automáticamente.
- **Clases y métodos previstos:** `Clientes`, `GestionClientes`, `Ficheros`, `Jsons`, `AplicacionConsola`.

**HU-65 · Conservar pagos de repostaje y `Pagos`**
- **Apartado:** «Las ventas y sus pagos» y conservación de la información anterior.
- **Quiero:** seguir registrando y consultando pagos de repostaje con los campos y comportamientos que ya tenía `Pagos`.
- **Condiciones:** `PagoVenta` (tienda) queda separado de `PAGO_REPOSTAJE` (repostajes antiguos); los identificadores antiguos se conservan sin transformarlos. El dato real heredado es `src/src/pagos.csv` y `src/src/PagosJson.json`: un pago con ID 1, cliente 1, fecha `08/02/2002`, importe `70,00`, litros `40,00` y combustible `gasolina` en minúscula.
- **Menú:** `M10 → 1. Modo CSV/JSON` → opciones 4 y 5 del menú heredado; la comprobación en MySQL de `PAGO_REPOSTAJE` usa sus propios datos de semilla (IDs antiguos 1 y 2 ya ocupados en `03_datos.sql`), no una migración de los archivos.
- **Rechazos:** cliente inexistente, importe o litros ≤ 0, combustible no permitido en el modelo heredado, duplicar un identificador antiguo.
- **Control:** Java mantiene `Pagos` y `GestionPagos`; MySQL aplica `UNIQUE` en `id_pago_antiguo` y `CHECK` de importe, litros y combustible en mayúsculas. La diferencia de formato (`gasolina` minúscula en archivo frente a `GASOLINA` en SQL) confirma que no hay carga directa automática (Q7).
- **Clases y métodos previstos:** `Pagos`, `GestionPagos`, `PagoRepostaje`; `Ficheros`, `Jsons`.

**HU-66 · Comprobar CSV, JSON y migración tras JDBC**
- **Apartado:** «La nueva persistencia debe convivir con las alternativas anteriores» (Fase 2 §2: documentar cómo comprobar las dos alternativas con los datos anteriores).
- **Quiero:** verificar con los datos reales de Fase 1 que CSV y JSON siguen funcionando después de añadir MySQL, y dejar documentado el contraste de resultados esperados.
- **Condiciones:** se ejecutan las 9 pruebas existentes (3 de dominio y 6 de persistencia, último resultado verde documentado el 22/11/2026) y la migración CSV→JSON con respaldo `backup-json-*` del JSON previo y conservación de IDs. Contraste mínimo con datos reales: `clientes.csv` y `clientesJson.json` contienen los clientes 1 (`dilan santacruz`, `622129376`, `3173JXZ`) y 2 (`pepito`, `672381298`, `1213DFC`); `pagos.csv` y `PagosJson.json` contienen el pago 1 del cliente 1 (`08/02/2002`, `70,00`, `40,00`, `gasolina`). Tras las operaciones del menú heredado, CSV y JSON deben seguir conteniendo esos registros y los nuevos IDs consecutivos; MySQL no participa en este modo.
- **Menú:** `M10 → 2. Comprobar CSV y JSON con datos anteriores` (ejecuta la batería de comprobaciones heredada) y `M10 → 3. Migrar CSV a JSON`.
- **Rechazos:** JSON inválido, pérdida de IDs o sobrescritura sin respaldo del JSON anterior, regresión de las 9 pruebas.
- **Control:** Java ejecuta las mismas comprobaciones que en Fase 1; `mvn test` debe seguir en verde antes y después de añadir JDBC. No se migran estos datos a MySQL (Q7): las colisiones de `id_cliente_antiguo`/`id_pago_antiguo` ya ocupados por la semilla, el combustible en minúscula y el `double` frente a `DECIMAL` lo desaconsejan.
- **Clases y métodos previstos:** `MigraCSVToJson`, `Ficheros`, `Jsons`; `DominioTest`, `PersistenceIntegrationTest` en `src/test/java`.

### Bloque 11 · Utilidades y demostración JDBC (HU-67 a HU-70)

**HU-67 · Utilidad Java de DDL para base de pruebas**
- **Apartado:** Fase 2 §3.2 «Definición de datos (RA2.e)» y §3.1 «Conexión (RA2.a, c, d)».
- **Quiero:** preparar una base de pruebas separada desde Java y volverla a su estado inicial, sin poner en riesgo la base `gasolinera`.
- **Condiciones:**
  1. La única base permitida es `gasolinera_verificacion` (lista blanca de una entrada, Q3). Antes de conectar se valida que la URL apunta a esa base y, después de conectar, se comprueba `Connection.getCatalog()`; cualquier otra URL o catálogo (en particular `gasolinera`) se rechaza antes de ejecutar nada.
  2. La conexión se configura con `GASOLINERA_DB_URL`, `GASOLINERA_DB_USER` y `GASOLINERA_DB_PASSWORD`; sin credenciales en Git. Para `CREATE/DROP DATABASE` la utilidad usa una conexión administrativa al servidor (URL sin esquema), y para DDL/DML una conexión a la base permitida.
  3. Los scripts `sql/01_esquema.sql`, `sql/02_triggers.sql` y `sql/03_datos.sql` se leen en UTF-8 desde la carpeta `sql/` del proyecto y se adaptan **en memoria** (Q4): se sustituye el nombre de la base por `gasolinera_verificacion`, se eliminan `CREATE DATABASE`/`USE` y las directivas `DELIMITER`, y `02_triggers.sql` se trocea por el delimitador `//`. Los archivos originales no se modifican y no se invoca `mysql.exe`.
  4. `prepararBasePruebas()` crea la base y carga `01`→`03` en orden; `restablecer()` ejecuta `DROP DATABASE gasolinera_verificacion` (nombre constante, nunca construido con texto del usuario) y vuelve a prepararla.
- **Menú:** `M11 → 1. Preparar/restablecer base de pruebas` (la clase de utilidad también se puede ejecutar por separado).
- **Rechazos:** variables de entorno ausentes o vacías, servidor no disponible, URL o catálogo distintos de `gasolinera_verificacion`, intento de `DROP` sobre otro nombre, script no encontrado o con sentencia incompleta.
- **Control:** Java usa `Statement` para DDL (los valores de datos van en los scripts de semilla) dentro de `try-with-resources`; MySQL crea las 21 tablas InnoDB, los 9 triggers y los datos. La ejecución previa del 2026-12-30 sobre `gasolinera_verificacion` queda registrada en `src/Cambios.md` §3.1; esta HU implementa el equivalente Java a esas cargas manuales.
- **Clases y métodos previstos:** `ConexionMySQL`, `UtilidadBaseDatos.prepararBasePruebas`, `restablecer`, `leerYAdaptarScript`, `validarBasePermitida`; `sql/01_esquema.sql`, `sql/02_triggers.sql`, `sql/03_datos.sql`.

**HU-68 · Procedimiento almacenado desde el menú**
- **Apartado:** Fase 2 §3.6 «Procedimiento almacenado (RA2.k)».
- **Quiero:** llamar desde el menú a un procedimiento real de MySQL con `CallableStatement` y ver su resultado.
- **Condiciones:** `sp_resumen_ticket(IN p_referencia VARCHAR(40))` devuelve una fila con `referencia`, `importe_total`, `cobrado` (suma de `PAGO_VENTA`), `devuelto` (suma de `DEVOLUCION` de sus líneas) y `pendiente_devolver` (total menos devuelto). Es una consulta de solo lectura útil para revisar un ticket. `UtilidadBaseDatos` instala el procedimiento al preparar o restablecer `gasolinera_verificacion`.
- **Menú:** elegir CSV o JSON al iniciar la aplicación y seleccionar `6. Consultar resumen de ticket en MySQL (HU-68)`; introducir la referencia del ticket.
- **Rechazos:** referencia nula/vacía, ticket inexistente (el procedimiento no devuelve fila y el servicio lo indica), procedimiento no instalado (`SQLSTATE` de rutina inexistente).
- **Control:** Java pasa la referencia con `CallableStatement` (`{call sp_resumen_ticket(?)}`), procesa el `ResultSet` y cierra conexión, llamada y resultado con `try-with-resources`; la conexión exige que la URL y el catálogo sean `gasolinera_verificacion`.
- **Clases y métodos:** `AplicacionConsola.consultarResumenTicket`, `ServicioVenta.resumenTicketProcedimiento`, `LlamadaProcedimiento.consultarPorReferencia`, `UtilidadBaseDatos` y `sql/05_procedimiento_resumen_ticket.sql`.

**HU-69 · Verificar triggers de precios y rollback**
- **Apartado:** Fase 2 §3.7 «Disparadores» y Fase 1 «El registro automático de cambios de precio».
- **Quiero:** comprobar desde el menú que el trigger de precios funciona en todos los casos y se revierte con un `ROLLBACK`.
- **Condiciones:** la comprobación tiene dos partes: (a) desde la aplicación, con `M11 → 3`, que cambia un precio dentro de una transacción de demostración, confirma y lee el historial, y después repite con `ROLLBACK`; (b) desde una herramienta SQL externa (cliente `mysql` o MySQL Workbench) conectada a `gasolinera_verificacion`, siguiendo los pasos manuales documentados en `docs/MEMORIA_FASE2.md` §7, porque el enunciado pide explícitamente repetir el cambio «desde una herramienta SQL». Se verifican producto, precio anterior, precio nuevo y fecha/hora; que alta de producto, guardar el mismo precio y cambiar solo la descripción no añaden historial; que el cambio + `ROLLBACK` revierte precio e historial; y que un ticket anterior conserva su precio cobrado (ticket de la semilla: línea 8 con `15.00` aunque el producto 6 esté en `15.50`).
- **Menú:** `M11 → 3. Comprobar trigger y rollback`; muestra el resultado de cada caso. La parte con herramienta SQL se documenta en la memoria, no se ejecuta desde Java.
- **Rechazos:** entrada de historial tras `ROLLBACK`, historial modificado al guardar el mismo precio o la descripción, `UPDATE`/`DELETE` ordinario sobre `HISTORIAL_PRECIO` (triggers de protección, ya verificados con `ERROR 1644` el 2026-12-30).
- **Control:** MySQL ejecuta los 9 triggers sobre InnoDB; Java muestra la comparación antes y después y gestiona la transacción de demostración.
- **Clases y métodos previstos:** `ServicioCatalogo`, `CatalogoRepositoryJDBC`; `UtilidadBaseDatos` (caso de rollback); `sql/02_triggers.sql`, `sql/04_comprobaciones.sql`.

**HU-70 · Transacción con commit y con fallo + rollback**
- **Apartado:** Fase 2 §3.5 «Transacciones (RA2.j)» y Fase 2 §2 «Cuando una operación requiera varios cambios…».
- **Quiero:** ver una operación de varios pasos que se confirma con `commit` y repetirla provocando un fallo para comprobar el `rollback`.
- **Condiciones:** la demostración usa una única conexión con `autoCommit = false` y reutiliza las inserciones de `EstacionRepositoryJDBC` (estación + configuración + surtidor) dentro de esa transacción, sin duplicar la lógica de alta de HU-01. En el modo «Confirmar» se hace `commit` y la estación aparece en `M1 → 2`. En el modo «Provocar fallo», tras el primer `INSERT` correcto se ejecuta un segundo paso que incumple una restricción real (por ejemplo un surtidor con `codigo_equipo` duplicado o un `numero_visible` repetido en la estación), se captura la excepción, se hace `rollback` y se comprueba que no quedó ni la estación; resultados, sentencias y conexión se cierran con `try-with-resources`.
- **Menú:** `M11 → 4. Demostrar commit y rollback`; elegir «Confirmar» o «Provocar fallo» y consultar el estado antes y después.
- **Rechazos:** datos a medias tras el fallo, recursos sin cerrar, `PreparedStatement` sin parametrizar, `commit` parcial de algunos pasos.
- **Control:** Java gestiona `commit`/`rollback` y `try-with-resources`; MySQL aplica la restricción (`UNIQUE`/`FK`/`CHECK`) que provoca el fallo.
- **Clases y métodos previstos:** `UtilidadBaseDatos.demostrarTransaccion(boolean provocarFallo)`, `SoporteTransacciones` (conexión y cierre), `EstacionRepositoryJDBC`; `ConexionMySQL`.

### Bloque 12 · Escenarios ausentes detectados en la revisión global (HU-71 a HU-73)

**HU-71 · Alta conjunta de producto y primer acuerdo de suministro**
- **Apartado:** «La tienda y sus productos» y «Los proveedores del catálogo» (Fase 1:73-75: no se confirma un alta incompleta, también para productos).
- **Quiero:** dar de alta un producto (envasado o a granel) junto con su primer acuerdo con un proveedor en una sola operación.
- **Condiciones:** se introducen a la vez los datos del producto (HU-25/HU-26) y los del acuerdo (proveedor existente, referencia del proveedor, precio de compra > 0, plazo ≥ 0); el producto nace `ACTIVO`; la pareja proveedor-producto es única. Producto y acuerdo se confirman juntos o no se guarda nada.
- **Menú:** `M4 → 5. Alta de producto con primer acuerdo`; comprobar con `M4 → 3` y `M5 → 3`.
- **Rechazos:** datos de producto inválidos (precio, modalidad, precisión), proveedor inexistente, precio de compra ≤ 0, plazo < 0, pareja proveedor-producto repetida, fallo en el segundo `INSERT` (rollback del producto).
- **Control:** `ServicioCatalogo.altaProductoConAcuerdo` coordina ambos repositorios con el mismo `SoporteTransacciones`; las reglas de producto y acuerdo siguen en el dominio y en los `CHECK`/`UNIQUE`/`FK` de MySQL.
- **Clases y métodos previstos:** `Producto`, `ProductoEnvasado`, `ProductoGranel`, `AcuerdoSuministro`; `ServicioCatalogo.altaProductoConAcuerdo`; `CatalogoRepositoryJDBC.insertarProducto`, `ProveedorRepositoryJDBC.insertarAcuerdo`.

**HU-72 · Catálogo de funciones y extensión futura**
- **Apartado:** «El personal y la organización del trabajo» (Fase 1:41: la empresa prevé añadir otras funciones con información específica).
- **Quiero:** consultar las funciones existentes y poder dar de alta, modificar o dar de baja la definición de una función en `FUNCION`, dejando preparada la extensión.
- **Condiciones:** el catálogo inicial tiene las 4 funciones (`CAJERO`, `EXPENDEDOR`, `RESPONSABLE_TIENDA`, `JEFE_ESTACION`) con sus campos específicos (límite de devoluciones; acreditación; presupuesto; nivel). La consulta muestra qué campos exige cada una. El alta/modificación de la fila `FUNCION` solo exige código único, nombre y descripción. La baja de una función sin asignaciones es posible; si tiene `ASIGNACION_FUNCION`, la `FK` con `RESTRICT` la rechaza.
- **Límite actual (decisión D2 pendiente):** los triggers `trg_asignacion_funcion_bi/bu` solo aceptan los 4 códigos y rechazan cualquier otro («La función no tiene una regla de asignación definida»). Por tanto, una función nueva puede crearse en el catálogo pero **no asignarse** a un empleado hasta que se autorice y diseñe la ampliación de triggers y de la validación de dominio. Esta HU no modifica triggers.
- **Menú:** `M2 → 7. Catálogo de funciones` (listar, alta, modificar, baja de definición).
- **Rechazos:** código repetido, nombre vacío, función con asignaciones al intentar borrar, intento de asignar una función nueva no soportada (rechazo claro que remite a D2).
- **Control:** Java valida código/nombre y muestra el mapa de campos por función; MySQL aplica `UNIQUE` y `FK RESTRICT`; los triggers de asignación siguen siendo la autoridad de los 4 códigos.
- **Clases y métodos previstos:** `Funcion`; `ServicioPersonal.gestionarCatalogoFunciones`; `PersonalRepositoryJDBC.listarFunciones`, `insertarFuncion`, `actualizarFuncion`, `eliminarFuncion`.

**HU-73 · Bajas ordinarias y cierre de lote con sus dependencias**
- **Apartado:** Fase 2 §2 (alta, consulta, modificación y **baja** de las entidades) y reglas de integridad del esquema.
- **Quiero:** dar de baja entidades ordinarias y cerrar lotes, recibiendo un resultado claro según las dependencias reales.
- **Condiciones y efectos por entidad (calculados de las FK de `01_esquema.sql`):**

  | Entidad | Se puede borrar cuando… | Efecto de las FK |
  |---|---|---|
  | Estación (`M1 → 7`) | No tiene configuración, surtidores, empleados, ventas ni incidencias | Todas esas FK son `RESTRICT`; una estación creada por HU-01 nunca es borrable por el menú: se rechaza con el motivo |
  | Empleado (`M2 → 8`) | No tiene asignaciones de función, ventas ni devoluciones | `ASIGNACION_FUNCION`, `VENTA`, `DEVOLUCION` → `RESTRICT`; subordinados e incidencias quedan con `id_supervisor`/`id_empleado = NULL` (`SET NULL`) |
  | Cliente (`M3 → 8`) | No tiene tarjeta, ventas ni inscripciones | `TARJETA`, `VENTA`, `INSCRIPCION_CAMPANA` → `RESTRICT` |
  | Tarjeta (`M3 → 8`) | Solo tarjetas sin titular; una tarjeta asignada se conserva para trazabilidad (primero se desasigna si el negocio lo autoriza) | `TARJETA` no tiene tablas hijas; la regla de no borrar titular es de servicio |
  | Lote (`M3 → 8/9`) | Sin tarjetas (`RESTRICT`); el cierre de lote cambia `estado` a `CERRADO` y no impide consultarlo | `TARJETA.id_lote` → `RESTRICT` |
  | Campaña (`M6 → 5`) | Sin inscripciones | `INSCRIPCION_CAMPANA` → `RESTRICT` |
  | Incidencia (`M9 → 5`) | No tiene tablas hijas; el menú pide confirmación antes de borrar | Sin FK dependientes |

  Toda baja que deba comprobar varias filas bloquea primero la fila padre con `SELECT ... FOR UPDATE`, cuenta dependencias y borra o rechaza en la misma transacción.
- **Menú:** `M1 → 7`, `M2 → 8`, `M3 → 8/9`, `M6 → 5`, `M9 → 5`.
- **Rechazos:** entidad inexistente, borrado con dependencias `RESTRICT` (mensaje que indica qué las bloquea), intento de borrar tarjeta asignada, confirmación cancelada.
- **Control:** Java comprueba dependencias y emite los bloqueos; MySQL aplica `RESTRICT`/`SET NULL` y la transacción confirma o revierte.
- **Clases y métodos previstos:** servicios de cada área (`baja...`), repositorios agrupados con `contarDependencias`/`eliminar`, `SoporteTransacciones`.

---

## 3. Cobertura de las reglas pendientes de Fase 1

| Regla pendiente (`CONTEXT.md` §4) | Historias que la cubren | Comprobación corta desde el menú |
|---|---|---|
| Alta conjunta de estación + configuración + surtidor | HU-01, HU-70 | `M1 → 1` con fallo provocado: no queda estación |
| Impedir borrar el último surtidor | HU-06 | `M1 → 6` sobre la estación con un solo surtidor: rechazo |
| Detectar ciclos indirectos de supervisión | HU-16 | `M2 → 6`: intentar cerrar un ciclo A→B→A y uno A→B→C→A: ambos rechazados |
| Evitar solapamiento de la misma función | HU-15 | `M2 → 4`: dos periodos que se cruzan para la misma función: rechazo |
| Mantener al menos un acuerdo por proveedor y producto | HU-33, HU-37, HU-38 | `M5 → 5` sobre el último acuerdo: rechazo |
| Confirmar venta con líneas y total correcto | HU-48, HU-52 | `M7 → 3` con carrito vacío: rechazo |
| Marcar pagada solo con suma exacta | HU-49, HU-50 | `M7 → 6` con pago parcial y `M7 → 7`: rechazo hasta igualar el total |
| Devoluciones pagadas, acumuladas y simultáneas | HU-53 a HU-59 | `M8 → 1` desde dos ejecuciones sobre la misma línea |
| Modalidad y precisión en persistencia | HU-31, HU-45, HU-46, HU-54, HU-55 | `M7 → 2` y `M8 → 1` con `1,5` y `0,1256 kg`: rechazo |
| No superar tarjetas emitidas respecto al lote | HU-23 | `M3 → 6` hasta agotar el lote: rechazo |

### 3.1 Escenarios añadidos por la revisión global (HU-71 a HU-73)

La revisión con `grill-with-docs` detectó tres huecos que no cubría ninguna ficha existente; se añaden como HU-71 a HU-73 (detalle completo en el Bloque 12):

| Hueco detectado | Historia | Comprobación corta |
|---|---|---|
| Alta conjunta de producto + primer acuerdo (Fase 1:73-75) | HU-71 | `M4 → 1` con producto y acuerdo: todo o nada; producto sin acuerdo: rechazo |
| Catálogo de `FUNCION` y preparación para funciones futuras (Fase 1:41) | HU-72 | `M2 → 7` lista las 4 funciones y sus campos; las funciones nuevas requieren ampliar triggers (decisión D2) |
| Bajas ordinarias permitidas por Fase 2 §2 (estación, empleado, cliente, campaña, incidencia, cierre de lote) | HU-73 | `M1/M2/M3/M6/M9 → Baja`: borrado con dependencias `RESTRICT` o efectos `SET NULL` documentados |

## 4. Estado y límites

- **No se ha implementado nada de este catálogo.** Los 9 servicios por área, los repositorios JDBC agrupados, `UtilidadBaseDatos`, `LlamadaProcedimiento` y las opciones `M1`–`M11` siguen pendientes; hoy `persistence/mysql` solo contiene `ConexionMySQL` y `PruebaConexionMySQL`.
- **Estado de la verificación SQL:** el catálogo inicial se redactó sin ejecutar SQL. El 2026-12-30 se verificó la Fase 1 sobre la base aislada `gasolinera_verificacion` (21 tablas, 9 triggers, 118 filas, `ROLLBACK` del precio, 7 casos negativos y conexión JDBC correcta), según la evidencia de `src/Cambios.md` §3.1; la base `gasolinera` no se modificó. Esta revisión global tampoco ejecutó SQL. Quedan pendientes las pruebas JDBC de Fase 2 (bloqueos, transacciones, procedimiento y triggers desde la aplicación) y el rechazo de autosupervisión directa (`MF1-01` parcial).
- El detalle de las reglas garantizadas y pendientes está en `docs/REGLAS_NEGOCIO.md` y `docs/MODELO_RELACIONAL.md`; la memoria de Fase 2 (5 casos de uso, seguimiento `MF1`, runbook y decisiones) está en `docs/MEMORIA_FASE2.md`.
- **Documentación no actualizada en esta fase por orden del usuario:** `README.md`, `CONTEXT.md`, `arquitectura.md` y `docs/REGLAS_NEGOCIO.md` conservan redacción anterior (algunas notas de «pendiente de verificación SQL» han quedado desactualizadas respecto a `src/Cambios.md`); se actualizarán al cerrar la Fase 2 con autorización expresa.
- **Decisiones pendientes de aprobación antes de implementar ciertas HU:** `D1` numeración de tickets (HU-48) y `D2` gestión de funciones nuevas y sus triggers (HU-72), detalladas en `docs/MEMORIA_FASE2.md` §8. El resto del catálogo ya puede pasarse a implementación en el orden propuesto en esa memoria.
