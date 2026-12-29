# Catálogo de historias de usuario — Gasolinera con MySQL, Fase 2

> Todas las historias están **pendientes de implementar**. Este documento es el análisis previo a la programación.
> No se ha ejecutado ningún script SQL ni conexión MySQL para preparar este catálogo.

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
| `M1` | Estaciones y surtidores | HU-01 a HU-06 |
| `M2` | Personal y funciones | HU-07 a HU-16 |
| `M3` | Clientes y tarjetas | HU-17 a HU-24 |
| `M4` | Productos y precios | HU-25 a HU-32 |
| `M5` | Proveedores y acuerdos | HU-33 a HU-38 |
| `M6` | Campañas | HU-39 a HU-43 |
| `M7` | Ventas y cobros | HU-44 a HU-52 |
| `M8` | Devoluciones | HU-53 a HU-59 |
| `M9` | Incidencias | HU-60 a HU-63 |
| `M10` | CSV/JSON y pagos antiguos | HU-64 a HU-66 |
| `M11` | Utilidades y demostración JDBC | HU-67 a HU-70 |
| `0` | Salir | — |

**Nombres previstos para el código nuevo** (no existen todavía):

- Servicios en `gasolinera.service`: `ServicioEstacion`, `ServicioPersonal`, `ServicioCliente`, `ServicioCatalogo`, `ServicioProveedor`, `ServicioCampana`, `ServicioVenta`, `ServicioDevolucion`, `ServicioIncidencia`.
- Repositorios JDBC en `gasolinera.persistence.mysql`: `<Entidad>RepositoryJDBC`, además de `UtilidadBaseDatos` y `LlamadaProcedimiento`.
- Las entidades de `gasolinera.domain.*` y `gasolinera.model.*` ya existen y se reutilizan.

**Notas de análisis:**

- El análisis se ha guiado con la skill `grilling` instalada en el proyecto, equivalente a `grill-with-docs` de Matt Pocock (esta última no está instalada en este entorno).
- El inventario de 69 historias de GitHub Copilot citado en el enunciado no está en el repositorio ni en la bóveda. Este catálogo es propio: tiene **70 historias** y cubre el relato de Fase 1 y las reglas pendientes de `CONTEXT.md` §4 y `docs/REGLAS_NEGOCIO.md` §4.

## 1. Inventario de requisitos: qué controla Java y qué controla MySQL

| Regla o requisito | Java (servicio y dominio) | MySQL (esquema, trigger o transacción) | Historias |
|---|---|---|---|
| Alta conjunta de estación + configuración + surtidor | Agrupa los tres datos y usa una transacción | `UNIQUE`, `FK`, `CHECK` y `commit`/`rollback` de todo el conjunto | HU-01 |
| No borrar el último surtidor | Bloquea la estación, cuenta y decide | `SELECT ... FOR UPDATE` y borrado en la misma transacción | HU-06 |
| Sin ciclos indirectos de supervisión | Recorre la cadena de supervisores y rechaza | Trigger rechaza autosupervisión directa; bloqueo de filas en el cambio | HU-16 |
| Sin periodos solapados de una misma función | Compara fechas con las demás asignaciones | Bloqueo del empleado en la transacción; `CHECK` de fechas ordenadas | HU-15 |
| Proveedor y producto con al menos un acuerdo | Exige acuerdo en el alta y en la baja | Bloqueo de padres y conteo de acuerdos en la transacción | HU-33, HU-37, HU-38 |
| Venta confirmada solo con líneas y total correcto | Calcula el total desde las líneas | Bloqueo de la cabecera y suma de importes en la transacción | HU-48, HU-52 |
| Venta pagada solo si los pagos suman el total | Comprueba la suma antes de marcar | Bloqueo de la venta y cambio de estado en la transacción | HU-50 |
| Devoluciones sobre venta pagada y sin pasar el límite | Valida modalidad, cantidades e importe acumulado | Bloqueo de venta y línea; `CHECK` de cada fila | HU-54 a HU-59 |
| Modalidad y precisión en líneas y devoluciones | `ProductoEnvasado` y `ProductoGranel` validan | `CHECK` de positividad y escala; lectura del producto antes de escribir | HU-31, HU-45, HU-46, HU-54, HU-55 |
| Tarjetas emitidas ≤ cantidad del lote | Cuenta las tarjetas del lote | Bloqueo de la fila del lote y control en la transacción | HU-23 |
| Historial de precios por trigger | Lee y muestra el historial; no inserta filas | Trigger `AFTER UPDATE` y triggers que protegen el historial | HU-29, HU-30, HU-69 |
| Unicidad, referencias y valores de una fila | Validación de dominio antes de enviar datos | `PK`, `UNIQUE`, `FK`, `NOT NULL`, `CHECK` y triggers | Todas |
| Compatibilidad CSV, JSON y `Pagos` | Conserva `Clientes`, `Pagos`, CSV y JSON | Tablas `CLIENTE` y `PAGO_REPOSTAJE` separadas de `PAGO_VENTA` | HU-64 a HU-66 |
| JDBC: conexión, DDL, procedimiento, transacciones | `try-with-resources`, `PreparedStatement`, `CallableStatement` | Base de pruebas separada, procedimiento almacenado, `commit`/`rollback` | HU-67 a HU-70 |

---

## 2. Catálogo de historias de usuario

### Bloque 1 · Estaciones, configuración y surtidores (HU-01 a HU-06)

**HU-01 · Alta conjunta de estación**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** dar de alta una estación con su ficha de facturación y al menos un surtidor en una sola operación.
- **Condiciones:** código interno único, nombre, dirección, teléfono y fecha de apertura; una sola configuración con código único, serie, siguiente número > 0 y texto de pie; al menos un surtidor con código de equipo único. Se confirma todo junto o no se guarda nada.
- **Menú:** `M1 → 1. Alta conjunta de estación`; comprobar con `M1 → 2. Consultar estación por código`: aparecen la ficha y sus surtidores.
- **Rechazos:** estación sin ficha ni surtidor, ficha repetida o compartida, código de estación o equipo duplicado, fallo en el último *insert*.
- **Control:** Java agrupa la operación y gestiona la transacción; MySQL aplica `UNIQUE`, `FK` y `CHECK`.
- **Clases y métodos previstos:** `Estacion`, `ConfiguracionFacturacion`, `Surtidor`; `ServicioEstacion.altaConjunta`; `EstacionRepositoryJDBC.insertarConjunto`.

**HU-02 · Consultar estaciones**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** listar estaciones y buscar una por código o nombre para ver su ficha y surtidores.
- **Condiciones:** se muestra cada estación con su configuración y la lista de surtidores; la búsqueda devuelve vacío si no hay coincidencias.
- **Menú:** `M1 → 2. Consultar estaciones`; elegir «Listar» o «Buscar por código/nombre».
- **Rechazos:** código o nombre inexistente (mensaje claro, sin error de aplicación).
- **Control:** Java recorre el resultado y reconstruye los objetos sin duplicarlos; MySQL devuelve las filas con `JOIN`.
- **Clases y métodos previstos:** `Estacion`, `ConfiguracionFacturacion`, `Surtidor`; `ServicioEstacion.consultar`, `buscarPorCodigo`; `EstacionRepositoryJDBC.listarConDetalle`.

**HU-03 · Modificar datos de estación**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** corregir el nombre, la dirección, el teléfono o la fecha de apertura de una estación.
- **Condiciones:** la estación debe existir; los datos obligatorios no quedan vacíos.
- **Menú:** `M1 → 3. Modificar estación`; después, `M1 → 2` muestra los datos actualizados.
- **Rechazos:** estación inexistente, campo obligatorio vacío, cambio del código interno para no romper referencias.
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
- **Condiciones:** código de equipo único en toda la empresa; número visible único dentro de esa estación (puede repetirse en otra estación); combustible y estado válidos. Un surtidor averiado sigue perteneciendo a su estación.
- **Menú:** `M1 → 5. Gestionar surtidores`; comprobar con `M1 → 2`.
- **Rechazos:** estación inexistente, código de equipo repetido, mismo número visible en la misma estación, valor de combustible o estado no permitido.
- **Control:** Java valida los valores; MySQL aplica `UNIQUE`, `FK` y `CHECK`.
- **Clases y métodos previstos:** `Surtidor`, `EstadoSurtidor`, `Combustible`; `ServicioEstacion.altaSurtidor`, `modificarSurtidor`; `EstacionRepositoryJDBC.guardarSurtidor`.

**HU-06 · Baja de surtidor y protección del último**
- **Apartado:** Las estaciones y su puesta en servicio.
- **Quiero:** retirar un surtidor, pero nunca dejar una estación sin ninguno.
- **Condiciones:** antes de borrar se bloquea la fila de la estación y se cuenta cuántos surtidores quedan; el borrado se hace en la misma transacción.
- **Menú:** `M1 → 6. Dar de baja surtidor`; comprobar con `M1 → 2`: la estación sigue teniendo al menos un surtidor.
- **Rechazos:** intentar borrar el último surtidor, surtidor inexistente, surtidor con ventas o pagos asociados que impiden el borrado.
- **Control:** Java bloquea y cuenta dentro de la transacción; MySQL aplica `RESTRICT` y `SELECT ... FOR UPDATE`.
- **Clases y métodos previstos:** `Surtidor`; `ServicioEstacion.bajaSurtidor`; `EstacionRepositoryJDBC.eliminarSurtidorProtegido`.

### Bloque 2 · Personal, funciones y supervisión (HU-07 a HU-16)

**HU-07 · Alta de empleado**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** registrar un empleado con su estación y, si procede, su supervisor.
- **Condiciones:** número interno único, documento, nombre, al menos un medio de contacto, fecha de incorporación y estación existente; el supervisor, si se indica, debe existir. Puede no tener funciones al principio.
- **Menú:** `M2 → 1. Alta de empleado`; comprobar con `M2 → 2. Consultar empleados`.
- **Rechazos:** número interno repetido, sin teléfono ni email, estación o supervisor inexistente, empleado que se supervisa a sí mismo.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE`, `FK` y trigger de autosupervisión.
- **Clases y métodos previstos:** `Empleado`; `ServicioPersonal.altaEmpleado`; `PersonalRepositoryJDBC.insertarEmpleado`.

**HU-08 · Consultar empleados**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** listar o buscar empleados y ver su estación, supervisor y funciones.
- **Condiciones:** se muestra el supervisor actual y el historial de funciones con fechas y condiciones.
- **Menú:** `M2 → 2. Consultar empleados`; elegir «Listar» o «Buscar por número/nombre».
- **Rechazos:** empleado inexistente (mensaje claro).
- **Control:** Java reconstruye el grafo de empleado, supervisor y asignaciones; MySQL devuelve las filas relacionadas.
- **Clases y métodos previstos:** `Empleado`, `AsignacionFuncion`; `ServicioPersonal.consultar`; `PersonalRepositoryJDBC.listarConDetalle`.

**HU-09 · Modificar empleado y cambiar de estación**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** actualizar los datos de contacto o cambiar la estación de adscripción de un empleado.
- **Condiciones:** se conservan el número interno, la identidad, la antigüedad y la autoría de sus ventas anteriores.
- **Menú:** `M2 → 3. Modificar empleado`; comprobar con `M2 → 2` y con el listado de ventas antiguas (`M7 → 5`).
- **Rechazos:** estación inexistente, quitar todos los medios de contacto, cambiar el número interno.
- **Control:** Java valida los datos; MySQL mantiene las FKs de las ventas anteriores.
- **Clases y métodos previstos:** `Empleado`; `ServicioPersonal.modificar`; `PersonalRepositoryJDBC.actualizarEmpleado`.

**HU-10 · Asignar función de cajero**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `CAJERO` con su límite autorizado para devoluciones.
- **Condiciones:** fechas ordenadas y límite positivo; se guarda la fecha de inicio y la de fin cuando termine.
- **Menú:** `M2 → 4. Asignar función`; elegir `CAJERO`; comprobar con `M2 → 2`.
- **Rechazos:** fechas invertidas, límite ≤ 0, campos específicos faltantes, solapamiento con otro periodo de `CAJERO`.
- **Control:** Java valida fechas, valor y solapamiento; MySQL aplica trigger de campos por función y `CHECK` de fechas.
- **Clases y métodos previstos:** `Funcion`, `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`; `PersonalRepositoryJDBC.insertarAsignacion`.

**HU-11 · Asignar función de expendedor**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `EXPENDEDOR` con número y caducidad de la acreditación para combustibles.
- **Condiciones:** número y caducidad presentes los dos, o ausentes los dos; fechas ordenadas.
- **Menú:** `M2 → 4. Asignar función`; elegir `EXPENDEDOR`.
- **Rechazos:** acreditación a medias, fechas invertidas, solapamiento de la misma función.
- **Control:** Java valida la pareja de campos y el solapamiento; MySQL aplica `CHECK` y trigger.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`; `PersonalRepositoryJDBC.insertarAsignacion`.

**HU-12 · Asignar función de responsable de tienda**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `RESPONSABLE_TIENDA` con su presupuesto autorizado de compras.
- **Condiciones:** presupuesto positivo y fechas ordenadas.
- **Menú:** `M2 → 4. Asignar función`; elegir `RESPONSABLE_TIENDA`.
- **Rechazos:** presupuesto ≤ 0, fechas invertidas, solapamiento de la misma función.
- **Control:** Java valida datos y solapamiento; MySQL aplica `CHECK` y trigger.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`; `PersonalRepositoryJDBC.insertarAsignacion`.

**HU-13 · Asignar función de jefe de estación**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar la función `JEFE_ESTACION` con su nivel de autorización para operaciones excepcionales.
- **Condiciones:** nivel positivo y fechas ordenadas.
- **Menú:** `M2 → 4. Asignar función`; elegir `JEFE_ESTACION`.
- **Rechazos:** nivel ≤ 0, fechas invertidas, solapamiento de la misma función.
- **Control:** Java valida datos y solapamiento; MySQL aplica `CHECK` y trigger.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.asignarFuncion`; `PersonalRepositoryJDBC.insertarAsignacion`.

**HU-14 · Retirar y recuperar una función**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** cerrar un periodo de función y volver a asignarla después con otras condiciones.
- **Condiciones:** se guarda la fecha de fin del periodo anterior; el historial queda intacto; no se crea otro empleado ni cambia la autoría de sus operaciones.
- **Menú:** `M2 → 5. Cerrar función` y `M2 → 4. Asignar función`; comprobar con `M2 → 2`: aparecen los dos periodos.
- **Rechazos:** fecha de fin anterior a la de inicio, nuevo periodo solapado con el anterior, modificar o borrar un periodo histórico cerrado.
- **Control:** Java gestiona fechas y bloquea al empleado en la transacción; MySQL conserva el historial.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.cerrarFuncion`; `PersonalRepositoryJDBC.actualizarAsignacion`.

**HU-15 · Funciones simultáneas, sin funciones y sin solapamientos**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** permitir varias funciones distintas a la vez y periodos sin función, pero no dos periodos de la misma función que se crucen.
- **Condiciones:** la comparación se hace por pareja empleado + función; funciones diferentes pueden solaparse.
- **Menú:** `M2 → 4. Asignar función` y `M2 → 2. Consultar empleados`: comprobar un empleado con dos funciones a la vez y otro sin funciones.
- **Rechazos:** dos periodos de la misma función con fechas que se cruzan, fechas invertidas.
- **Control:** Java comprueba intervalos; MySQL bloquea la fila del empleado en la transacción.
- **Clases y métodos previstos:** `AsignacionFuncion`; `ServicioPersonal.validarSolapamiento`; `PersonalRepositoryJDBC.asignacionSolapada`.

**HU-16 · Gestionar la supervisión sin ciclos**
- **Apartado:** El personal y la organización del trabajo.
- **Quiero:** asignar, cambiar o quitar el supervisor de un empleado, con un máximo de uno.
- **Condiciones:** un empleado puede no tener supervisor o tener uno; una persona puede supervisar a varios o a ninguno. Antes de guardar se recorre la cadena para detectar ciclos.
- **Menú:** `M2 → 6. Cambiar supervisor`; comprobar con `M2 → 2`: se ve la jerarquía y quién no tiene supervisor.
- **Rechazos:** autosupervisión, ciclo indirecto (A supervisa a B y B a A), supervisor inexistente.
- **Control:** Java recorre la jerarquía; MySQL rechaza autosupervisión por trigger y bloquea filas en la transacción.
- **Clases y métodos previstos:** `Empleado`; `ServicioPersonal.cambiarSupervisor`; `PersonalRepositoryJDBC.actualizarSupervisor`.

### Bloque 3 · Clientes y tarjetas (HU-17 a HU-24)

**HU-17 · Alta de cliente registrado**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** registrar un cliente con código único, nombre y al menos un medio de contacto.
- **Condiciones:** la matrícula y los otros medios de contacto son opcionales; si se indica matrícula, no puede repetirse.
- **Menú:** `M3 → 1. Alta de cliente`; comprobar con `M3 → 2. Consultar clientes`.
- **Rechazos:** código repetido, matrícula repetida, sin teléfono ni email.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` y `NOT NULL`.
- **Clases y métodos previstos:** `Cliente`; `ServicioCliente.alta`; `ClienteRepositoryJDBC.insertar`.

**HU-18 · Consultar clientes**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** listar o buscar clientes por código, nombre o matrícula.
- **Condiciones:** se muestra también si tienen tarjeta y en qué campañas participan.
- **Menú:** `M3 → 2. Consultar clientes`.
- **Rechazos:** búsqueda sin coincidencias (mensaje claro).
- **Control:** Java presenta los resultados; MySQL consulta con `JOIN` opcionales.
- **Clases y métodos previstos:** `Cliente`; `ServicioCliente.consultar`, `buscar`; `ClienteRepositoryJDBC.listarConDetalle`.

**HU-19 · Modificar datos de cliente**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** corregir el nombre o los datos de contacto de un cliente registrado.
- **Condiciones:** se conserva su código, sus tarjetas, sus campañas y sus ventas anteriores.
- **Menú:** `M3 → 3. Modificar cliente`; comprobar con `M3 → 2`.
- **Rechazos:** cliente inexistente, quitar todos los medios de contacto, repetir matrícula.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` y `FK`.
- **Clases y métodos previstos:** `Cliente`; `ServicioCliente.modificar`; `ClienteRepositoryJDBC.actualizar`.

**HU-20 · Registrar un lote de tarjetas**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** registrar un lote recibido antes de entregar sus tarjetas.
- **Condiciones:** cantidad positiva y estado permitido; las tarjetas del lote quedan sin titular.
- **Menú:** `M3 → 4. Alta de lote`; comprobar con `M3 → 5. Consultar lotes y tarjetas`.
- **Rechazos:** cantidad ≤ 0, estado no permitido, referencia de lote repetida.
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
- **Quiero:** dar de alta una tarjeta de un lote antes de entregarla a un cliente.
- **Condiciones:** número de tarjeta único, lote existente y sin titular todavía; la fecha de asignación queda vacía.
- **Menú:** `M3 → 6. Alta de tarjeta`; comprobar con `M3 → 5` (filtro «Sin asignar»).
- **Rechazos:** número repetido, lote inexistente, fecha de asignación informada sin titular.
- **Control:** Java valida la coherencia; MySQL aplica `UNIQUE`, `FK` y trigger de titular y fechas.
- **Clases y métodos previstos:** `Tarjeta`; `ServicioCliente.altaTarjeta`; `ClienteRepositoryJDBC.insertarTarjeta`.

**HU-23 · No superar la cantidad del lote**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** que el sistema impida registrar más tarjetas de las recibidas en un lote.
- **Condiciones:** al alta se bloquea la fila del lote, se cuentan las tarjetas ya registradas y se permite la inserción solo si queda margen; todo en una transacción.
- **Menú:** `M3 → 6. Alta de tarjeta`; comprobar con `M3 → 5`: el lote nunca muestra más tarjetas que su cantidad.
- **Rechazos:** lote agotado, intentos simultáneos que juntos superen la cantidad del lote.
- **Control:** Java bloquea y cuenta en la transacción; MySQL aplica `SELECT ... FOR UPDATE`.
- **Clases y métodos previstos:** `LoteTarjeta`, `Tarjeta`; `ServicioCliente.validarAforoLote`; `ClienteRepositoryJDBC.insertarTarjetaControlada`.

**HU-24 · Asignar tarjeta a un cliente**
- **Apartado:** Los clientes y las tarjetas de fidelización.
- **Quiero:** entregar una tarjeta sin titular a un cliente registrado.
- **Condiciones:** el cliente no tiene otra tarjeta; la tarjeta no tiene titular; la fecha de asignación no es anterior a la de emisión.
- **Menú:** `M3 → 7. Asignar tarjeta`; comprobar con `M3 → 2`: el cliente muestra su tarjeta.
- **Rechazos:** cliente inexistente, cliente con tarjeta ya asignada, tarjeta con titular, fecha de asignación anterior a la emisión.
- **Control:** Java valida las reglas; MySQL aplica `UNIQUE` en titular y trigger de fechas.
- **Clases y métodos previstos:** `Tarjeta`, `Cliente`; `ServicioCliente.asignarTarjeta`; `ClienteRepositoryJDBC.actualizarTarjeta`.

### Bloque 4 · Productos e historial de precios (HU-25 a HU-32)

**HU-25 · Alta de producto envasado**
- **Apartado:** La tienda y sus productos.
- **Quiero:** registrar un producto que se vende por unidades completas.
- **Condiciones:** referencia comercial única, descripción, precio > 0, formato del envase y estado válido; sin precisión de pesada.
- **Menú:** `M4 → 1. Alta de producto`; elegir «Envasado»; comprobar con `M4 → 3. Consultar catálogo`.
- **Rechazos:** referencia repetida, precio ≤ 0, formato vacío, precisión de pesada informada.
- **Control:** Java valida la modalidad; MySQL aplica `UNIQUE`, `CHECK` de modalidad y coherencia.
- **Clases y métodos previstos:** `ProductoEnvasado`; `ServicioCatalogo.altaProducto`; `CatalogoRepositoryJDBC.insertarProducto`.

**HU-26 · Alta de producto a granel**
- **Apartado:** La tienda y sus productos.
- **Quiero:** registrar un producto que se vende por kilogramos.
- **Condiciones:** referencia única, descripción, precio > 0, precisión de pesada entre 0 y 3 y estado válido; sin formato de envase.
- **Menú:** `M4 → 1. Alta de producto`; elegir «Granel».
- **Rechazos:** referencia repetida, precio ≤ 0, precisión fuera de 0–3, formato de envase informado.
- **Control:** Java valida la modalidad; MySQL aplica `UNIQUE` y `CHECK` de modalidad.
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
- **Rechazos:** producto inexistente, precio ≤ 0 o vacío.
- **Control:** Java envía solo los cambios; MySQL trigger no inserta historial si el precio es igual.
- **Clases y métodos previstos:** `Producto`; `ServicioCatalogo.modificarDatos`; `CatalogoRepositoryJDBC.actualizarDatos`.

**HU-29 · Cambiar precio y generar historial**
- **Apartado:** El registro automático de cambios de precio.
- **Quiero:** cambiar el precio de venta y que MySQL guarde automáticamente el cambio.
- **Condiciones:** el historial registra producto, precio anterior, precio nuevo y fecha y hora; el alta del producto y guardar el mismo precio no generan entrada. Java no inserta en el historial.
- **Menú:** `M4 → 2. Modificar producto` (cambiar precio); comprobar con `M4 → 4. Consultar historial de precios` y en MySQL.
- **Rechazos:** precio ≤ 0, producto inexistente, intentar editar o borrar una fila del historial.
- **Control:** MySQL trigger `AFTER UPDATE` y triggers de protección del historial; Java solo consulta.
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
- **Control:** Java `ProductoEnvasado` y `ProductoGranel` validan y calculan; MySQL comprueba positividad y escala en la fila.
- **Clases y métodos previstos:** `Producto.calcularImporte`, `ValidacionDominio`; `ServicioVenta.prepararLinea`.

**HU-32 · Precio histórico y reversión del historial**
- **Apartado:** El registro automático de cambios de precio y «Las ventas y sus pagos».
- **Quiero:** comprobar que un cambio de precio deshecho no deja rastro y que un ticket antiguo conserva el precio cobrado.
- **Condiciones:** un cambio de precio dentro de una transacción con `ROLLBACK` revierte precio y fila de historial; las líneas de venta guardan su precio unitario aplicado.
- **Menú:** `M11 → 3. Comprobar trigger y rollback`, y `M7 → 5. Consultar ticket` de una venta anterior al cambio.
- **Rechazos:** intentar recalcular un ticket antiguo con el precio nuevo del catálogo.
- **Control:** InnoDB revierte el trigger con la transacción; Java conserva el precio de la línea.
- **Clases y métodos previstos:** `LineaVenta`, `HistorialPrecio`; `ServicioCatalogo.comprobarRollback`; `VentaRepositoryJDBC.consultarTicket`.

### Bloque 5 · Proveedores y acuerdos (HU-33 a HU-38)

**HU-33 · Alta conjunta de proveedor y acuerdo**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** dar de alta un proveedor junto con su primer acuerdo de suministro en una sola operación.
- **Condiciones:** código interno único, identificación fiscal, razón social y contacto; acuerdo con producto existente, referencia del proveedor, precio de compra > 0 y plazo ≥ 0. Todo se confirma junto o nada.
- **Menú:** `M5 → 1. Alta conjunta de proveedor`; comprobar con `M5 → 3. Consultar acuerdos`.
- **Rechazos:** proveedor sin acuerdo, código repetido, producto inexistente, pareja proveedor-producto repetida.
- **Control:** Java agrupa la transacción; MySQL aplica `UNIQUE`, `FK` y `CHECK`.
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
- **Condiciones:** precio > 0, plazo ≥ 0 y no repetir la pareja proveedor-producto.
- **Menú:** `M5 → 2. Modificar acuerdo`; comprobar con `M5 → 3`.
- **Rechazos:** acuerdo inexistente, precio ≤ 0, plazo < 0, pareja duplicada.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` y `CHECK`.
- **Clases y métodos previstos:** `AcuerdoSuministro`; `ServicioProveedor.modificarAcuerdo`; `ProveedorRepositoryJDBC.actualizarAcuerdo`.

**HU-36 · Añadir otro acuerdo a un proveedor o producto**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** ampliar las relaciones de suministro sin duplicar acuerdos vigentes.
- **Condiciones:** proveedor y producto existentes; cada pareja aparece una sola vez.
- **Menú:** `M5 → 4. Añadir acuerdo`; comprobar con `M5 → 3`.
- **Rechazos:** pareja ya registrada, proveedor o producto inexistente, precio ≤ 0.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE` y `FK`.
- **Clases y métodos previstos:** `AcuerdoSuministro`; `ServicioProveedor.altaAcuerdo`; `ProveedorRepositoryJDBC.insertarAcuerdo`.

**HU-37 · Baja de acuerdo sin aislar a nadie**
- **Apartado:** Los proveedores del catálogo.
- **Quiero:** retirar un acuerdo, pero impedir que un proveedor o un producto se queden sin ninguno.
- **Condiciones:** se bloquean los dos padres, se cuentan los acuerdos restantes y se borra en la misma transacción solo si cada uno conserva al menos uno.
- **Menú:** `M5 → 5. Dar de baja acuerdo`; comprobar con `M5 → 3`: proveedor y producto siguen teniendo acuerdo.
- **Rechazos:** borrar el último acuerdo del proveedor o del producto, acuerdo inexistente.
- **Control:** Java bloquea y cuenta en la transacción; MySQL aplica `SELECT ... FOR UPDATE` y `RESTRICT`.
- **Clases y métodos previstos:** `AcuerdoSuministro`; `ServicioProveedor.bajaAcuerdoProtegida`; `ProveedorRepositoryJDBC.eliminarAcuerdoProtegido`.

**HU-38 · Baja de proveedor o producto retirado**
- **Apartado:** Los proveedores del catálogo y «La tienda y sus productos».
- **Quiero:** dar de baja un proveedor o un producto retirado sin romper la trazabilidad.
- **Condiciones:** un producto retirado conserva al menos su último acuerdo; no se borra nada que esté en líneas de venta o devoluciones.
- **Menú:** `M5 → 6. Dar de baja proveedor/producto`; comprobar con `M4 → 3` y `M5 → 3`.
- **Rechazos:** producto con ventas, proveedor con acuerdos activos u otras dependencias, producto sin acuerdo de referencia.
- **Control:** Java comprueba dependencias; MySQL aplica `RESTRICT`.
- **Clases y métodos previstos:** `Proveedor`, `Producto`; `ServicioProveedor.baja`, `ServicioCatalogo.baja`; `ProveedorRepositoryJDBC.eliminar`, `CatalogoRepositoryJDBC.eliminar`.

### Bloque 6 · Campañas e inscripciones (HU-39 a HU-43)

**HU-39 · Alta de campaña**
- **Apartado:** Las campañas promocionales.
- **Quiero:** registrar una campaña con código único, nombre, descripción y fechas.
- **Condiciones:** la fecha de fin no puede ser anterior a la de inicio; puede crearse sin inscritos.
- **Menú:** `M6 → 1. Alta de campaña`; comprobar con `M6 → 2. Consultar campañas`.
- **Rechazos:** código repetido, fecha de fin anterior a la de inicio.
- **Control:** Java valida las fechas; MySQL aplica `UNIQUE` y `CHECK`.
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

**HU-43 · Rechazos de campañas e inscripciones**
- **Apartado:** Las campañas promocionales.
- **Quiero:** recibir un mensaje claro cuando una inscripción o una campaña no cumple las reglas.
- **Condiciones:** los mensajes indican la regla incumplida y no dejan datos a medias.
- **Menú:** `M6 → 1` y `M6 → 3`, con los casos inválidos; comprobar con `M6 → 2` y `M6 → 4` que no se añadió nada.
- **Rechazos:** fechas invertidas, código repetido, cliente sin registro, inscripción duplicada.
- **Control:** Java valida antes de escribir; MySQL bloquea con `UNIQUE`, `FK` y `CHECK`.
- **Clases y métodos previstos:** `Campana`, `InscripcionCampana`; `ServicioCampana.validar`; `CampanaRepositoryJDBC`.

### Bloque 7 · Ventas, líneas y cobros (HU-44 a HU-52)

**HU-44 · Preparar una venta**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** empezar una venta en una estación, con un empleado y un cliente opcional.
- **Condiciones:** estación y empleado existentes; el cliente puede faltar (compra anónima); un carrito sin líneas todavía no es una venta registrada.
- **Menú:** `M7 → 1. Preparar venta`; elegir estación, empleado y «Anónima» o código de cliente.
- **Rechazos:** estación o empleado inexistente, cliente inexistente, intentar registrar un carrito vacío.
- **Control:** Java mantiene el carrito en memoria; MySQL solo recibe la venta al confirmarla.
- **Clases y métodos previstos:** `Venta`, `EstadoVenta`; `ServicioVenta.preparar`; `VentaRepositoryJDBC`.

**HU-45 · Añadir línea de producto envasado**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** añadir un producto envasado al carrito por unidades completas.
- **Condiciones:** cantidad entera positiva; se guarda el precio aplicado del catálogo y el importe calculado; número de orden único dentro del ticket.
- **Menú:** `M7 → 2. Añadir línea`; comprobar el importe en `M7 → 4. Ver carrito`.
- **Rechazos:** cantidad `1,5`, cantidad ≤ 0, número de línea repetido, producto inexistente.
- **Control:** Java `ProductoEnvasado` valida y calcula; MySQL `CHECK` de línea y precio.
- **Clases y métodos previstos:** `LineaVenta`, `ProductoEnvasado`; `ServicioVenta.añadirLinea`.

**HU-46 · Añadir línea de producto a granel**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** añadir un producto a granel con cantidad decimal y ver su importe.
- **Condiciones:** cantidad decimal ≤ la precisión de pesada del producto; precio aplicado e importe redondeados a 2 decimales; número de orden único.
- **Menú:** `M7 → 2. Añadir línea`; comprobar en `M7 → 4. Ver carrito`.
- **Rechazos:** cantidad con más decimales de los admitidos (por ejemplo `0,1256` con precisión 3), cantidad ≤ 0, número de línea repetido.
- **Control:** Java `ProductoGranel` valida y calcula; MySQL `CHECK` de cantidad e importe.
- **Clases y métodos previstos:** `LineaVenta`, `ProductoGranel`; `ServicioVenta.añadirLinea`.

**HU-47 · Revisar carrito y total**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** ver todas las líneas del carrito y el total antes de confirmar.
- **Condiciones:** el total es la suma de los importes de las líneas; el carrito vacío no se puede confirmar.
- **Menú:** `M7 → 4. Ver carrito`.
- **Rechazos:** carrito vacío al intentar confirmar, línea con importe incoherente.
- **Control:** Java calcula el total desde las líneas; MySQL no confirma sin líneas.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`; `ServicioVenta.resumenCarrito`.

**HU-48 · Confirmar venta con líneas y total correcto**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** registrar la venta con todas sus líneas y su total en una sola transacción.
- **Condiciones:** al menos una línea; el total guardado coincide con la suma de importes; se bloquea la cabecera; se usa la serie y el siguiente número de la configuración de la estación.
- **Menú:** `M7 → 3. Confirmar venta`; comprobar con `M7 → 5. Consultar ticket`: estado `CONFIRMADA` y total correcto.
- **Rechazos:** carrito vacío, total no coincidente, estación sin configuración, fallo al insertar una línea (nada queda guardado).
- **Control:** Java coordina la transacción; MySQL bloquea la cabecera y aplica `FK`, `UNIQUE` y `CHECK`.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`, `ConfiguracionFacturacion`; `ServicioVenta.confirmar`; `VentaRepositoryJDBC.confirmarTransaccional`.

**HU-49 · Registrar un pago de la venta**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** registrar un cobro en efectivo o con tarjeta para una venta confirmada.
- **Condiciones:** importe positivo, medio permitido, fecha y hora; se permite un pago parcial mientras la venta no se marque como pagada.
- **Menú:** `M7 → 6. Registrar pago`; comprobar con `M7 → 5. Consultar ticket`: aparece el pago y el cobrado acumulado.
- **Rechazos:** venta inexistente, importe ≤ 0, medio de pago no permitido, pago sobre una venta ya `PAGADA`.
- **Control:** Java valida el importe y el medio; MySQL aplica `FK` y `CHECK`.
- **Clases y métodos previstos:** `PagoVenta`, `MedioPago`; `ServicioVenta.registrarPago`; `VentaRepositoryJDBC.insertarPago`.

**HU-50 · Marcar venta como pagada solo con el total exacto**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** cerrar el cobro de una venta solo cuando la suma de pagos coincide exactamente con su total.
- **Condiciones:** se bloquea la fila de la venta, se suman los pagos y se cambia el estado a `PAGADA` solo si la suma es igual; permite uno o varios pagos.
- **Menú:** `M7 → 7. Marcar como pagada`; comprobar con `M7 → 5`: estado `PAGADA` y «Cobrado = Total».
- **Rechazos:** suma inferior o superior al total, sin pagos, dos cierres simultáneos que alteren la suma.
- **Control:** Java suma y decide bajo bloqueo; MySQL mantiene el estado y la transacción.
- **Clases y métodos previstos:** `Venta`, `PagoVenta`; `ServicioVenta.marcarPagada`; `VentaRepositoryJDBC.marcarPagadaBloqueada`.

**HU-51 · Consultar ticket por referencia**
- **Apartado:** Las ventas y sus pagos.
- **Quiero:** localizar un ticket por su referencia o por cliente y fecha, y ver líneas, precios cobrados y pagos.
- **Condiciones:** cada línea muestra el precio aplicado en su momento; un cambio posterior del catálogo no altera el ticket.
- **Menú:** `M7 → 5. Consultar ticket`; introducir la referencia.
- **Rechazos:** referencia inexistente (mensaje claro).
- **Control:** Java reconstruye venta, líneas y pagos sin duplicar líneas; MySQL devuelve las filas con `JOIN`.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`, `PagoVenta`; `ServicioVenta.consultarTicket`; `VentaRepositoryJDBC.leerTicketCompleto`.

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
- **Condiciones:** la venta debe estar `PAGADA`; se muestran las líneas con cantidad comprada, ya devuelta y pendiente.
- **Menú:** `M8 → 1. Registrar devolución`; buscar por referencia de ticket y elegir línea.
- **Rechazos:** ticket inexistente, venta no pagada, línea inexistente.
- **Control:** Java carga venta, línea y devoluciones previas; MySQL filtra por referencia y bloquea la venta.
- **Clases y métodos previstos:** `Venta`, `LineaVenta`, `Devolucion`; `ServicioDevolucion.preparar`; `DevolucionRepositoryJDBC.cargarLineaBloqueada`.

**HU-54 · Devolver producto envasado**
- **Apartado:** Las devoluciones.
- **Quiero:** devolver unidades completas de una línea pagada y registrar el importe a reintegrar.
- **Condiciones:** cantidad entera positiva ≤ pendiente; importe calculado con el precio cobrado en la línea y redondeo a 2 decimales; guardar motivo, empleado, fecha y hora y si es apto para revender.
- **Menú:** `M8 → 1. Registrar devolución`; comprobar con `M8 → 2. Consultar devoluciones` y `M7 → 5`.
- **Rechazos:** cantidad `1,5`, cantidad mayor que la pendiente, venta no pagada, motivo vacío.
- **Control:** Java valida modalidad e importe acumulado en la transacción; MySQL `CHECK` de fila y bloqueo.
- **Clases y métodos previstos:** `LineaVenta.registrarDevolucion`, `Devolucion`; `ServicioDevolucion.registrar`; `DevolucionRepositoryJDBC.insertar`.

**HU-55 · Devolver producto a granel**
- **Apartado:** Las devoluciones.
- **Quiero:** devolver una cantidad decimal de un producto a granel respetando su precisión.
- **Condiciones:** cantidad ≤ la precisión de pesada y ≤ la pendiente; importe con el precio cobrado y `HALF_UP`; registrar si es apto para revender (no implica volverlo al dispensador).
- **Menú:** `M8 → 1. Registrar devolución`; comprobar con `M8 → 2`.
- **Rechazos:** `0,1256` kg con precisión 3, cantidad que supera la pendiente, venta no pagada.
- **Control:** Java `ProductoGranel` valida y calcula; MySQL comprueba la fila.
- **Clases y métodos previstos:** `LineaVenta.registrarDevolucion`, `ProductoGranel`, `Devolucion`; `ServicioDevolucion.registrar`; `DevolucionRepositoryJDBC.insertar`.

**HU-56 · Devoluciones parciales sucesivas**
- **Apartado:** Las devoluciones.
- **Quiero:** hacer varias devoluciones parciales de la misma línea sin borrar ni modificar la línea original.
- **Condiciones:** cada devolución nueva se suma a las anteriores; la línea conserva su cantidad y su precio originales.
- **Menú:** `M8 → 1` dos veces sobre la misma línea; comprobar con `M8 → 2` y `M7 → 5`: la línea sigue intacta y aparecen las dos devoluciones.
- **Rechazos:** nueva devolución que supere el total comprado, modificar la línea original tras una devolución.
- **Control:** Java acumula cantidades e importes; MySQL conserva el historial de devoluciones.
- **Clases y métodos previstos:** `LineaVenta`, `Devolucion`; `ServicioDevolucion.registrar`; `DevolucionRepositoryJDBC.insertar`.

**HU-57 · Consultar devoluciones y total reintegrado**
- **Apartado:** Las devoluciones.
- **Quiero:** ver todas las devoluciones de un ticket o de una línea y cuánto se ha reintegrado en total.
- **Condiciones:** el total reintegrado nunca supera el importe original de la línea; el reintegro aparece separado de los pagos recibidos.
- **Menú:** `M8 → 2. Consultar devoluciones`; filtrar por referencia de ticket.
- **Rechazos:** ticket inexistente (mensaje claro).
- **Control:** Java suma los importes de las devoluciones; MySQL consulta la tabla `DEVOLUCION`.
- **Clases y métodos previstos:** `Devolucion`, `LineaVenta`; `ServicioDevolucion.consultar`; `DevolucionRepositoryJDBC.listarPorTicket`.

**HU-58 · Rechazar devoluciones no permitidas**
- **Apartado:** Las devoluciones.
- **Quiero:** recibir un rechazo claro cuando la devolución incumple la política comercial.
- **Condiciones:** se valida estado pagado, modalidad, cantidad pendiente e importe acumulado antes de insertar.
- **Menú:** `M8 → 1` con los casos inválidos; comprobar con `M8 → 2` que no se guardó nada.
- **Rechazos:** venta `CONFIRMADA` sin pagar, ticket inexistente, más unidades de las pendientes, reintegro acumulado mayor que el importe de la línea.
- **Control:** Java valida todas las reglas; MySQL rechaza filas inválidas y mantiene la transacción.
- **Clases y métodos previstos:** `ServicioDevolucion.validar`; `LineaVenta.registrarDevolucion`; `DevolucionRepositoryJDBC`.

**HU-59 · Devoluciones simultáneas desde dos ejecuciones**
- **Apartado:** Las devoluciones («Su implementación completa… considerando operaciones simultáneas»).
- **Quiero:** comprobar que dos devoluciones lanzadas a la vez no superan lo pendiente de una misma línea.
- **Condiciones:** cada transacción bloquea la venta y la línea (`SELECT ... FOR UPDATE`), vuelve a sumar las devoluciones previas y solo confirma si cabe; la otra se rechaza.
- **Menú:** abrir dos ejecuciones de la aplicación, elegir la misma línea y cantidades que por separado serían válidas pero juntas exceden el pendiente; comprobar con `M8 → 2` el total devuelto.
- **Rechazos:** la segunda operación concurrente que excede el límite, sin dejar filas duplicadas ni importes incorrectos.
- **Control:** Java bloquea y revalida dentro de la transacción; MySQL aplica el bloqueo de filas.
- **Clases y métodos previstos:** `ServicioDevolucion.registrarConcurrente`; `DevolucionRepositoryJDBC.cargarLineaBloqueada`, `insertar`.

### Bloque 9 · Incidencias (HU-60 a HU-63)

**HU-60 · Abrir incidencia**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** registrar una incidencia en una estación, aunque todavía no se sepa quién la atenderá.
- **Condiciones:** referencia única, descripción, fecha y hora de apertura y estado válido; el responsable puede quedar vacío.
- **Menú:** `M9 → 1. Abrir incidencia`; comprobar con `M9 → 4. Consultar incidencias`.
- **Rechazos:** referencia repetida, estación inexistente, descripción vacía.
- **Control:** Java valida los datos; MySQL aplica `UNIQUE`, `FK` y `CHECK`.
- **Clases y métodos previstos:** `Incidencia`, `EstadoIncidencia`; `ServicioIncidencia.abrir`; `IncidenciaRepositoryJDBC.insertar`.

**HU-61 · Asignar o cambiar responsable**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** asignar un empleado a una incidencia o cambiar el responsable actual.
- **Condiciones:** una incidencia tiene como mucho un responsable; un empleado puede hacerse cargo de varias; solo se conserva el responsable actual.
- **Menú:** `M9 → 2. Asignar responsable`; comprobar con `M9 → 4`.
- **Rechazos:** incidencia o empleado inexistente, asignación de dos responsables a la vez.
- **Control:** Java valida la existencia; MySQL aplica `FK` y `SET NULL` al borrar empleado.
- **Clases y métodos previstos:** `Incidencia`, `Empleado`; `ServicioIncidencia.asignarResponsable`; `IncidenciaRepositoryJDBC.actualizarResponsable`.

**HU-62 · Cambiar estado y consultar incidencias**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** actualizar el estado de una incidencia y listarlas por estación, responsable o estado.
- **Condiciones:** estados permitidos; se ve una incidencia sin asignar y un empleado con varias.
- **Menú:** `M9 → 3. Cambiar estado` y `M9 → 4. Consultar incidencias`.
- **Rechazos:** estado no permitido, incidencia inexistente.
- **Control:** Java valida el estado; MySQL aplica `CHECK` y `FK`.
- **Clases y métodos previstos:** `Incidencia`; `ServicioIncidencia.cambiarEstado`, `consultar`; `IncidenciaRepositoryJDBC.actualizarEstado`, `listar`.

**HU-63 · Separar incidencia, supervisor y función**
- **Apartado:** Las incidencias de trabajo.
- **Quiero:** que el responsable de una incidencia no se confunda con el supervisor ni con la función del empleado.
- **Condiciones:** cada dato se guarda en su propia relación y se muestra por separado en la consulta.
- **Menú:** `M9 → 4. Consultar incidencias` y `M2 → 2. Consultar empleados`.
- **Rechazos:** intentar asignar como responsable a un empleado inexistente o usar la supervisión como sustituto del responsable.
- **Control:** Java muestra tres bloques distintos; MySQL mantiene columnas y FKs independientes.
- **Clases y métodos previstos:** `Incidencia`, `Empleado`; `ServicioIncidencia.consultarDetalle`; `IncidenciaRepositoryJDBC.listarConDetalle`.

### Bloque 10 · Compatibilidad con CSV, JSON y `Pagos` (HU-64 a HU-66)

**HU-64 · Conservar clientes en CSV y JSON**
- **Apartado:** El encargo de Fase 1 («La aplicación anterior… conserva información en CSV y JSON»).
- **Quiero:** seguir dando de alta, listando y buscando clientes en CSV y JSON como antes.
- **Condiciones:** se mantienen `gasolinera.model.Clientes`, `ClienteRepository` y los archivos `src/src/clientes.csv` y `src/src/clientesJson.json`.
- **Menú:** `M10 → 1. Modo CSV/JSON` → opciones 1, 2 y 3 del menú heredado.
- **Rechazos:** los mismos que ya rechazaba la aplicación anterior (datos obligatorios vacíos, ID inexistente, JSON inválido).
- **Control:** Java conserva los servicios y repositorios antiguos sin reinterpretar registros; MySQL no sustituye a CSV ni JSON.
- **Clases y métodos previstos:** `Clientes`, `GestionClientes`, `Ficheros`, `Jsons`, `AplicacionConsola`.

**HU-65 · Conservar pagos de repostaje y `Pagos`**
- **Apartado:** «Las ventas y sus pagos» y conservación de la información anterior.
- **Quiero:** seguir registrando y consultando pagos de repostaje con los campos y comportamientos que ya tenía `Pagos`.
- **Condiciones:** `PagoVenta` (tienda) queda separado de `PAGO_REPOSTAJE` (repostajes antiguos); los identificadores antiguos se conservan sin transformarlos.
- **Menú:** `M10 → 1. Modo CSV/JSON` → opciones 4 y 5 del menú heredado; comprobar pagos antiguos en `PAGO_REPOSTAJE`.
- **Rechazos:** cliente inexistente, importe o litros ≤ 0, combustible no permitido, duplicar un identificador antiguo.
- **Control:** Java mantiene `Pagos` y `GestionPagos`; MySQL aplica `UNIQUE` en el identificador antiguo y `CHECK` de importe, litros y combustible.
- **Clases y métodos previstos:** `Pagos`, `GestionPagos`, `PagoRepostaje`; `Ficheros`, `Jsons`.

**HU-66 · Comprobar CSV, JSON y migración tras JDBC**
- **Apartado:** «La nueva persistencia debe convivir con las alternativas anteriores».
- **Quiero:** verificar con los datos anteriores que CSV y JSON siguen funcionando después de añadir MySQL.
- **Condiciones:** se ejecutan las pruebas existentes y se comprueba la migración CSV→JSON con respaldo del JSON previo y conservación de IDs.
- **Menú:** `M10 → 2. Comprobar CSV y JSON con datos anteriores` y `M10 → 3. Migrar CSV a JSON`.
- **Rechazos:** JSON inválido, pérdida de IDs o sobrescritura sin respaldo del JSON anterior.
- **Control:** Java ejecuta las mismas comprobaciones que en Fase 1; `mvn test` debe seguir en verde.
- **Clases y métodos previstos:** `MigraCSVToJson`, `Ficheros`, `Jsons`; pruebas existentes en `src/test/java`.

### Bloque 11 · Utilidades y demostración JDBC (HU-67 a HU-70)

**HU-67 · Utilidad Java de DDL para base de pruebas**
- **Apartado:** Fase 2 §3.2 «Definición de datos (RA2.e)».
- **Quiero:** preparar una base de pruebas separada desde Java y volverla a su estado inicial.
- **Condiciones:** la utilidad ejecuta el DDL y carga datos de prueba; la conexión se configura con `GASOLINERA_DB_URL`, `GASOLINERA_DB_USER` y `GASOLINERA_DB_PASSWORD`; no hay credenciales en Git.
- **Menú:** `M11 → 1. Preparar base de pruebas` (también se puede ejecutar por separado).
- **Rechazos:** variables de entorno ausentes o vacías, servidor MySQL no disponible, uso accidental de la base de producción.
- **Control:** Java usa `Statement` con `try-with-resources`; MySQL crea las 21 tablas, triggers y datos.
- **Clases y métodos previstos:** `ConexionMySQL`, `UtilidadBaseDatos.prepararBasePruebas`, `restablecer`; `sql/01_esquema.sql`, `sql/02_triggers.sql`, `sql/03_datos.sql`.

**HU-68 · Procedimiento almacenado desde el menú**
- **Apartado:** Fase 2 §3.6 «Procedimiento almacenado (RA2.k)».
- **Quiero:** llamar desde el menú a un procedimiento real de MySQL con `CallableStatement` y ver su resultado.
- **Condiciones:** el procedimiento devuelve, por ejemplo, el resumen de un ticket (total, cobrado y total devuelto); el script queda en `sql/` y se documenta.
- **Menú:** `M11 → 2. Resumen de ticket (procedimiento)`; introducir referencia de ticket y ver el resultado.
- **Rechazos:** ticket inexistente, parámetro nulo o inválido, procedimiento no instalado en la base.
- **Control:** Java usa `CallableStatement` y cierra recursos; MySQL ejecuta el procedimiento.
- **Clases y métodos previstos:** `LlamadaProcedimiento.resumenTicket`; script nuevo en `sql/`.

**HU-69 · Verificar triggers de precios y rollback**
- **Apartado:** Fase 2 §3.7 «Disparadores» y Fase 1 «El registro automático de cambios de precio».
- **Quiero:** comprobar desde el menú que el trigger de precios funciona en todos los casos y se revierte con un `ROLLBACK`.
- **Condiciones:** cambiar precio desde la aplicación y desde una herramienta SQL; verificar producto, precio anterior, precio nuevo y fecha/hora; comprobar que alta, mismo precio y cambio de descripción no añaden historial; provocar cambio + `ROLLBACK` y ver que desaparecen precio e historial; consultar un ticket anterior.
- **Menú:** `M11 → 3. Comprobar trigger y rollback`; muestra el resultado de cada caso.
- **Rechazos:** entrada de historial tras `ROLLBACK`, historial modificado al guardar el mismo precio o la descripción.
- **Control:** MySQL ejecuta los triggers sobre InnoDB; Java muestra la comparación antes y después.
- **Clases y métodos previstos:** `ServicioCatalogo`, `CatalogoRepositoryJDBC`; `sql/02_triggers.sql`, `sql/04_comprobaciones.sql`.

**HU-70 · Transacción con commit y con fallo + rollback**
- **Apartado:** Fase 2 §3.5 «Transacciones (RA2.j)» y Fase 2 §2 «Cuando una operación requiera varios cambios…».
- **Quiero:** ver una operación de varios pasos que se confirma con `commit` y repetirla provocando un fallo para comprobar el `rollback`.
- **Condiciones:** en la repetición, un paso posterior incumple una restricción de MySQL; al terminar, ninguno de los cambios anteriores queda guardado; resultados, sentencias y conexiones se cierran con `try-with-resources`.
- **Menú:** `M11 → 4. Demostrar commit y rollback`; elegir «Confirmar» o «Provocar fallo» y consultar el estado antes y después.
- **Rechazos:** datos a medias tras el fallo, recursos sin cerrar, `PreparedStatement` sin parametrizar.
- **Control:** Java gestiona `commit`/`rollback` y `try-with-resources`; MySQL aplica la restricción que provoca el fallo.
- **Clases y métodos previstos:** `ServicioEstacion.altaConjunta`, `UtilidadBaseDatos.demostrarTransaccion`; `ConexionMySQL`.

---

## 3. Cobertura de las reglas pendientes de Fase 1

| Regla pendiente (`CONTEXT.md` §4) | Historias que la cubren | Comprobación corta desde el menú |
|---|---|---|
| Alta conjunta de estación + configuración + surtidor | HU-01, HU-70 | `M1 → 1` con fallo provocado: no queda estación |
| Impedir borrar el último surtidor | HU-06 | `M1 → 6` sobre la estación con un solo surtidor: rechazo |
| Detectar ciclos indirectos de supervisión | HU-16 | `M2 → 6`: intentar cerrar el ciclo A→B→A: rechazo |
| Evitar solapamiento de la misma función | HU-15 | `M2 → 4`: dos periodos que se cruzan para la misma función: rechazo |
| Mantener al menos un acuerdo por proveedor y producto | HU-33, HU-37, HU-38 | `M5 → 5` sobre el último acuerdo: rechazo |
| Confirmar venta con líneas y total correcto | HU-48, HU-52 | `M7 → 3` con carrito vacío: rechazo |
| Marcar pagada solo con suma exacta | HU-49, HU-50 | `M7 → 6` con pago parcial y `M7 → 7`: rechazo hasta igualar el total |
| Devoluciones pagadas, acumuladas y simultáneas | HU-53 a HU-59 | `M8 → 1` desde dos ejecuciones sobre la misma línea |
| Modalidad y precisión en persistencia | HU-31, HU-45, HU-46, HU-54, HU-55 | `M7 → 2` y `M8 → 1` con `1,5` y `0,1256 kg`: rechazo |
| No superar tarjetas emitidas respecto al lote | HU-23 | `M3 → 6` hasta agotar el lote: rechazo |

## 4. Estado y límites

- **No se ha implementado nada de este catálogo.** Las clases `<Entidad>RepositoryJDBC`, los servicios nuevos y las opciones `M1`–`M11` están pendientes.
- **No se ha ejecutado ningún script SQL ni conexión MySQL** para este análisis. Las garantías que dependen de MySQL están declaradas en `sql/01_esquema.sql` y `sql/02_triggers.sql`, pero su funcionamiento real sigue pendiente de comprobación en un servidor.
- El detalle de las reglas ya garantizadas y de las pendientes está en `docs/REGLAS_NEGOCIO.md` y `docs/MODELO_RELACIONAL.md`.
