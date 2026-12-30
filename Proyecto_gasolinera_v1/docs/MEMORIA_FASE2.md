# Memoria de la Fase 2 · Gasolinera con MySQL y JDBC

- **Proyecto:** `Proyecto_gasolinera_v1` (repositorio `Acceso-a-datos`).
- **Fecha del análisis:** 2026-12-30.
- **Estado:** análisis global cerrado; HU-67 y HU-68 implementadas en Java y documentadas. La ejecución y comprobación real del procedimiento desde MySQL siguen pendientes.
- **Catálogo completo de historias:** [`docs/HISTORIAS_USUARIO.md`](HISTORIAS_USUARIO.md) (HU-01 a HU-73). Este documento es la memoria de Fase 2 y lo incorpora por referencia para no duplicar su contenido.
- **Alcance:** la implementación actual se limita a HU-67 y HU-68. Se conserva la persistencia CSV/JSON y el flujo heredado de `Pagos`; no se ha iniciado HU-69 ni el CRUD general.

---

## 1. Punto de partida real (evidencias)

| Pieza | Estado real | Evidencia |
|---|---|---|
| Aplicación de consola Fase 1 (CSV/JSON) | Operativa: menú de 5 opciones + `0. Salir` | `src/main/java/gasolinera/console/AplicacionConsola.java:68-77` |
| Modelos heredados `Clientes`, `Pagos` y servicios `GestionClientes`, `GestionPagos` | Operativos, conservados | `src/main/java/gasolinera/model/`, `service/` |
| Persistencia CSV/JSON y migración | Operativa, con escritura atómica y backup | `persistence/csv/Ficheros.java`, `persistence/json/Jsons.java`, `migration/MigraCSVToJson.java` |
| Dominio nuevo en memoria (11 paquetes) | Existe; sin persistencia JDBC | `src/main/java/gasolinera/domain/` |
| Pruebas JUnit | 9 pruebas (3 de dominio + 6 de persistencia), último resultado verde documentado el 22/11/2026 | `src/test/java/`, `docs/REGLAS_NEGOCIO.md:92`, `src/Cambios.md:140` |
| Scripts SQL Fase 1 | 21 tablas InnoDB, 9 triggers, semilla con IDs explícitos | `sql/01_esquema.sql`, `sql/02_triggers.sql`, `sql/03_datos.sql` |
| Verificación en servidor | Ejecutada el 2026-12-30 **solo** sobre `gasolinera_verificacion`: 21 tablas, 9 triggers, 118 filas, `pago_venta` = 6, `ROLLBACK` de precio, 7 casos negativos y `PruebaConexionMySQL` correcta | `src/Cambios.md:97-148` |
| Base `gasolinera` | Intacta: 21 tablas, 9 triggers, 117 filas, 5 `pago_venta` (sin el pago ID 6 de `MF1-03`) | `src/Cambios.md:134,164` |
| Código JDBC de datos | **No existe:** `persistence/mysql` solo tiene `ConexionMySQL` y `PruebaConexionMySQL` | `src/main/java/gasolinera/persistence/mysql/` |
| Conector JDBC | `com.mysql:mysql-connector-j:9.4.0` | `pom.xml:23-27`; Java 21 (`pom.xml:12-13`) |

**Conclusión:** la Fase 1 de archivos funciona; el modelo de dominio está construido en memoria; el SQL está verificado en una base aislada; pero toda la capa JDBC de operaciones (consultas y CRUD de las 21 tablas, transacciones de aplicación, procedimiento y demostración de triggers desde el menú) está por implementar.

---

## 2. Método de análisis: `grill-with-docs`

Se aplicó la skill `grill-with-docs` de Matt Pocock con sus dos skills asociadas, `grilling` y `domain-modeling`, presentes en `.opencode/skills/` y `.github/skills/`. El proceso fue:

1. Leer enunciados de Fase 1 y Fase 2, `AGENTS.md`, `CONTEXT.md`, `arquitectura.md`, `README.md`, reglas, modelo relacional, catálogo, `Cambios.md`, código Java y scripts SQL.
2. Construir el árbol de decisiones de la Fase 2 y encargar dos auditorías paralelas (catálogo HU-01..HU-70 y arquitectura Java/SQL).
3. Abrir una ronda única de preguntas con recomendación. El usuario aprobó Q1–Q8 y fijó límites de escritura.
4. Parchear las HU existentes y añadir solo tres historias para huecos reales (HU-71 a HU-73).

### Decisiones Q1–Q8 aprobadas

- **Q1 — Catálogo:** corregir las HU existentes; añadir solo los escenarios realmente ausentes (producto + acuerdo, catálogo de `FUNCION`, bajas ordinarias). Total: **73 HU**.
- **Q2 — Reglas agregadas:** una sola implementación por regla en servicios Java, con transacción y protocolo común de bloqueo; MySQL aporta `PK`, `UNIQUE`, `FK`, `NOT NULL`, `CHECK`, los 9 triggers y los bloqueos solicitados. No se añaden triggers nuevos sin autorización.
- **Q3 — Base de pruebas:** `gasolinera_verificacion` es la única base permitida para `HU-67`; rechazo de cualquier otra URL/catálogo, en particular `gasolinera`.
- **Q4 — Scripts:** lectura de `sql/01`–`03` en UTF-8 y adaptación en memoria (nombre de base, sin `USE`, sin `DELIMITER`, troceado por `//`); no se modifican los originales ni se usa `mysql.exe` desde Java.
- **Q5 — Capas:** 9 servicios por área funcional y repositorios JDBC **agrupados por área** (no uno por tabla), con un apoyo común de conexión/transacciones.
- **Q6 — Desfase objeto-relacional:** adaptación mínima de las entidades para reconstruirlas desde `ResultSet`, con cachés `Map<Integer, T>` y conservación de precios históricos.
- **Q7 — CSV/JSON/`Pagos`:** se conservan como alternativas independientes, sin migración automática a MySQL.
- **Q8 — Documentación:** autorizado modificar el catálogo y crear esta memoria; el resto de documentos se actualizará al cerrar la fase con permiso expreso.

---

## 3. Arquitectura objetivo (Fase 2 §4)

### 3.1 Capas y responsabilidades

```
Consola (M1..M11)          Recoge datos y muestra resultados. Sin SQL ni reglas.
   │
Servicios (9 por área)     Una implementación por regla; transacciones y bloqueos.
   │
Repositorios JDBC (9)      SQL parametrizado, ResultSet, mapeo a domain/model.
   │
MySQL 8.0                  PK, UNIQUE, FK, CHECK, triggers, bloqueos de fila.

CSV/JSON (Fase 1)          Clientes/Pagos + Ficheros/Jsons, independiente de MySQL.
```

- **Consola actual:** `AplicacionConsola` crea los servicios dentro de `ejecutar()` y en algún caso llama directamente al repositorio de clientes (`AplicacionConsola.java:117,137,151`). Al ampliar a `M1`–`M11`, la consola solo debe hablar con los servicios.
- **Servicios previstos (9):** `ServicioEstacion`, `ServicioPersonal`, `ServicioCliente`, `ServicioCatalogo`, `ServicioProveedor`, `ServicioCampana`, `ServicioVenta`, `ServicioDevolucion`, `ServicioIncidencia`.
- **Repositorios JDBC agrupados (9 + utilidades):** `EstacionRepositoryJDBC`, `PersonalRepositoryJDBC`, `ClienteRepositoryJDBC`, `CatalogoRepositoryJDBC`, `ProveedorRepositoryJDBC`, `CampanaRepositoryJDBC`, `VentaRepositoryJDBC`, `DevolucionRepositoryJDBC`, `IncidenciaRepositoryJDBC`, más `ConexionMySQL`, `SoporteTransacciones`, `UtilidadBaseDatos` y `LlamadaProcedimiento`.
- **Modelos heredados:** `model.Clientes` y `model.Pagos` siguen para CSV/JSON y `PAGO_REPOSTAJE`; no se mezclan con `domain.*`.

### 3.2 Protocolo común de transacciones y concurrencia (Q2)

Toda operación que agregue varias filas o compita con otra ejecución sigue este orden:

1. Abrir conexión y desactivar `autoCommit`.
2. Bloquear la(s) fila(s) padre con `SELECT ... FOR UPDATE`, en **orden fijo** (por ejemplo, siempre `VENTA` → `LINEA_VENTA`).
3. Volver a leer dentro de la transacción el estado y los agregados (sumas, conteos, cadena de supervisión, periodos).
4. Ejecutar la **única** implementación de la regla en el servicio/dominio.
5. Insertar/actualizar/borrar con `PreparedStatement`.
6. `commit()`; ante cualquier excepción, `rollback()` y cerrar recursos con `try-with-resources`.

Esto protege, entre otras, las carreras de: último surtidor/acuerdo, aforo del lote, solapamiento de funciones, ciclos de supervisión, suma de pagos y devoluciones acumuladas. Un `COUNT`/`SUM` previo sin bloquear al padre no es suficiente: dos transacciones podrían pasar la comprobación y exceder el límite entre las dos.

### 3.3 Una regla, una implementación (Fase 2 §4:121-124)

| Regla | Único lugar | Otras capas que no deben duplicarla |
|---|---|---|
| Devolución acumulada y reintegro | `LineaVenta.registrarDevolucion` + `ServicioDevolucion.registrar` | Los repositorios no calculan reintegros; no existen `preparar/validar/registrarConcurrente` paralelos |
| Solapamiento de funciones | `ServicioPersonal.validarSolapamiento` | HU-10..HU-15 la invocan; el trigger de MySQL solo valida campos específicos |
| Aforo del lote | `ServicioCliente.validarAforoLote`, llamado por `altaTarjeta` | No hay segundo método de inserción de tarjetas |
| Pago que no supera el total | `ServicioVenta.registrarPago` (misma regla que `Venta.agregarPago`) | HU-50 solo cambia el estado cuando la suma es exacta |
| Importe de línea por modalidad | `Producto.calcularImporte` / `validarCantidad` | HU-31, HU-45 y HU-46 comparten el código |
| Validación de combustible heredado | `GestionPagos`/`Pagos` para CSV/JSON | El `CHECK` SQL gobierna solo `PAGO_REPOSTAJE`/`SURTIDOR` en mayúsculas |

### 3.4 Desfase objeto-relacional y reconstrucción sin duplicados (Fase 2 §3.3)

Un `JOIN` de varias colecciones (venta × líneas × pagos × devoluciones) produce un producto cartesiano y filas repetidas. El patrón acordado es:

- Varias consultas ordenadas por `id` (cabecera, líneas, pagos, devoluciones; estación, configuración, surtidores).
- `Map<Integer, T>` por ID técnico para construir cada objeto una sola vez y reutilizar la instancia en las referencias circulares.
- Respetar los importes y precios guardados: el ticket 5 tiene la línea 8 con `precio_unitario = 15.00` aunque el producto 6 esté ahora a `15.50` (`sql/03_datos.sql:178,229`).

Adaptaciones mínimas previstas en el dominio (no aplicadas en esta fase):

- `Venta`: necesita un método de **carga** para adjuntar líneas, pagos y devoluciones ya existentes sin pasar por `agregarLinea` (que exige `PREPARACION` y toma el precio vigente) ni recalcular el total en `confirmar()`.
- `LineaVenta`: necesita un método de carga para adjuntar las devoluciones reconstruidas; el constructor público con `id` ya acepta precio e importe históricos (`LineaVenta.java:29-43`).
- `Devolucion`: el constructor actual exige venta `PAGADA` y no añade la devolución a la línea; la carga debe reutilizarse con cuidado para no duplicar la asociación.
- `Empleado.supervisor` es `final` (`Empleado.java:18`): hay que cargar los empleados en orden jerárquico (o dos pasadas: crear todos y resolver supervisores) para que la validación de cadena vea la jerarquía completa.
- `ConfiguracionFacturacion` y `Surtidor` exigen la `Estacion` ya construida.
- El polimorfismo `PRODUCTO.modalidad` decide entre `ProductoEnvasado` y `ProductoGranel`; los `DATETIME(3)` se leen con `rs.getObject(..., LocalDateTime.class)` y los decimales con `getBigDecimal`.

---

## 4. JDBC: conexión, recursos, DDL y procedimiento

### 4.1 API JDBC, controlador y protocolo (Fase 2 §3.1)

- **API JDBC:** conjunto de interfaces de Java (`java.sql.*`: `Connection`, `DriverManager`, `PreparedStatement`, `ResultSet`, `CallableStatement`) con el que programa la aplicación. No sabe hablar MySQL por sí sola.
- **Controlador (driver):** implementación de esas interfaces para MySQL. El proyecto usa `com.mysql:mysql-connector-j:9.4.0` (`pom.xml:23-27`), el conector oficial actual.
- **Protocolo:** el driver traduce las llamadas JDBC al protocolo de red de MySQL (sobre TCP, por defecto puerto 3306) y devuelve los resultados como objetos Java.
- **Ventaja de usar el conector:** permite ejecutar SQL real y transacciones contra el mismo motor que define el esquema, con tipos y bloqueos de InnoDB, sin cambiar el código de negocio.
- **Limitación:** el código queda acoplado al dialecto y a los tipos de MySQL (por ejemplo `DELIMITER` no es SQL del servidor, es una directiva del cliente; los `DATETIME(3)` o `DECIMAL` requieren conversión cuidadosa), y el comportamiento de bloqueos depende del motor InnoDB y del nivel de aislamiento.

La conexión se configura con `GASOLINERA_DB_URL`, `GASOLINERA_DB_USER` y `GASOLINERA_DB_PASSWORD`; no hay credenciales en Git. `ConexionMySQL.java` ya lee esas variables y `PruebaConexionMySQL` verificó la conexión el 2026-12-30.

### 4.2 Utilidad de base de pruebas (HU-67)

- Única base permitida: `gasolinera_verificacion`.
- Validación doble: la URL debe contener ese esquema antes de conectar y `Connection.getCatalog()` debe devolverlo después; cualquier otro caso se rechaza antes de ejecutar DDL.
- `prepararBasePruebas()`: crea la base (conexión administrativa sin esquema), y carga `01`→`03` y `05` adaptados en memoria.
- `restablecer()`: `DROP DATABASE gasolinera_verificacion` (nombre constante) y vuelve a preparar.
- Lectura UTF-8 de los archivos; eliminación en memoria de `CREATE DATABASE`/`USE` y `DELIMITER`; troceado de `02_triggers.sql` por `//`. Los originales no se tocan.

### 4.3 Recursos y sentencias (Fase 2 §3.4)

`Connection`, `Statement`, `PreparedStatement`, `CallableStatement` y `ResultSet` se gestionan con `try-with-resources`. Los valores variables siempre con `PreparedStatement` (el DDL de HU-67 puede usar `Statement`). Los recursos se cierran también cuando salta una excepción.

### 4.4 Procedimiento almacenado: `sp_resumen_ticket` (HU-68)

Es una consulta de solo lectura útil para revisar un ticket durante el cierre de caja. Recibe su referencia y devuelve el total, cobrado, devuelto y pendiente de devolver. `UtilidadBaseDatos` instala el archivo `sql/05_procedimiento_resumen_ticket.sql` después de crear el esquema, los triggers y los datos de prueba. El procesamiento del delimitador `//` ocurre en Java; `DELIMITER` no se envía al servidor.

```sql
DROP PROCEDURE IF EXISTS sp_resumen_ticket;
DELIMITER //

CREATE PROCEDURE sp_resumen_ticket(IN p_referencia VARCHAR(40))
BEGIN
    SELECT referencia_ticket AS referencia,
           importe_total AS importe_total,
           COALESCE((SELECT SUM(importe)
                     FROM PAGO_VENTA
                     WHERE id_venta = (SELECT id
                                       FROM VENTA
                                       WHERE referencia_ticket = p_referencia)), 0.00)
               AS cobrado,
           COALESCE((SELECT SUM(importe_reintegrado)
                     FROM DEVOLUCION
                     WHERE id_linea IN (SELECT id
                                        FROM LINEA_VENTA
                                        WHERE id_venta = (SELECT id
                                                          FROM VENTA
                                                          WHERE referencia_ticket = p_referencia))), 0.00)
               AS devuelto,
           importe_total
             - COALESCE((SELECT SUM(importe_reintegrado)
                         FROM DEVOLUCION
                         WHERE id_linea IN (SELECT id
                                            FROM LINEA_VENTA
                                            WHERE id_venta = (SELECT id
                                                              FROM VENTA
                                                              WHERE referencia_ticket = p_referencia))), 0.00)
               AS pendiente_devolver
    FROM VENTA
    WHERE referencia_ticket = p_referencia;
END//

DELIMITER ;
```

Recorrido desde el menú:

```
AplicacionConsola → ServicioVenta.resumenTicketProcedimiento
                 → LlamadaProcedimiento.consultarPorReferencia
                 → CallableStatement → ResultSet → ResumenTicket
```

`LlamadaProcedimiento` usa `{call sp_resumen_ticket(?)}` y asigna la referencia con `setString`. Si MySQL no devuelve una fila, el servicio comunica que el ticket no existe; los errores SQL se muestran con SQLState y mensaje. El menú actual ofrece la operación como opción 6 después de elegir CSV o JSON. Solo abre una conexión JDBC al seleccionar esa opción y la conexión está limitada a `gasolinera_verificacion`.

### 4.5 Triggers existentes (9)

- Autosupervisión directa en `EMPLEADO` (`bi`/`bu`).
- Titular y fechas de tarjeta (`bi`/`bu`).
- Historial de precios: `AFTER UPDATE` que inserta al cambiar `precio_venta`, y triggers que impiden `UPDATE`/`DELETE` del historial.
- Campos específicos de `ASIGNACION_FUNCION` (`bi`/`bu`) para los 4 códigos.

La regla de autosupervisión indirecta (ciclos de cualquier longitud) y los solapamientos no están en triggers: se implementan en Java con bloqueo (Q2).

---

## 5. Catálogo de historias (índice)

El catálogo completo, con **apartado, criterios de aceptación, menú, rechazos, control Java/MySQL y clases previstas** de cada HU, está en [`HISTORIAS_USUARIO.md`](HISTORIAS_USUARIO.md). Este índice permite localizar cada historia; la ficha manda sobre cualquier resumen.

| HU | Título | Menú |
|---|---|---|
| HU-01 | Alta conjunta de estación | M1 → 1 |
| HU-02 | Consultar estaciones | M1 → 2 |
| HU-03 | Modificar datos de estación | M1 → 3 |
| HU-04 | Modificar configuración de facturación | M1 → 4 |
| HU-05 | Alta y modificación de surtidor | M1 → 5 |
| HU-06 | Baja de surtidor y protección del último | M1 → 6 |
| HU-07 | Alta de empleado | M2 → 1 |
| HU-08 | Consultar empleados | M2 → 2 |
| HU-09 | Modificar empleado y cambiar de estación | M2 → 3 |
| HU-10 | Asignar función de cajero | M2 → 4 |
| HU-11 | Asignar función de expendedor | M2 → 4 |
| HU-12 | Asignar función de responsable de tienda | M2 → 4 |
| HU-13 | Asignar función de jefe de estación | M2 → 4 |
| HU-14 | Retirar y recuperar una función | M2 → 5 |
| HU-15 | Funciones simultáneas y sin solapamientos | M2 → 4/2 |
| HU-16 | Supervisión sin ciclos | M2 → 6 |
| HU-17 | Alta de cliente registrado | M3 → 1 |
| HU-18 | Consultar clientes | M3 → 2 |
| HU-19 | Modificar datos de cliente | M3 → 3 |
| HU-20 | Registrar un lote de tarjetas | M3 → 4 |
| HU-21 | Consultar lotes y tarjetas | M3 → 5 |
| HU-22 | Registrar tarjeta sin titular | M3 → 6 |
| HU-23 | No superar la cantidad del lote | M3 → 6 |
| HU-24 | Asignar tarjeta a un cliente | M3 → 7 |
| HU-25 | Alta de producto envasado | M4 → 1 |
| HU-26 | Alta de producto a granel | M4 → 1 |
| HU-27 | Consultar catálogo | M4 → 3 |
| HU-28 | Descripción/estado sin tocar precio | M4 → 2 |
| HU-29 | Cambiar precio y generar historial | M4 → 2 |
| HU-30 | Consultar y proteger historial | M4 → 4 |
| HU-31 | Validar cantidad e importe por modalidad | M7 → 2 |
| HU-32 | Precio histórico y reversión | M11 → 3 / M7 → 5 |
| HU-33 | Alta conjunta proveedor + acuerdo | M5 → 1 |
| HU-34 | Consultar proveedores y acuerdos | M5 → 3 |
| HU-35 | Modificar un acuerdo | M5 → 2 |
| HU-36 | Añadir otro acuerdo | M5 → 4 |
| HU-37 | Baja de acuerdo sin aislar | M5 → 5 |
| HU-38 | Proteger proveedor/producto retirado | M5 → 6 |
| HU-39 | Alta de campaña | M6 → 1 |
| HU-40 | Consultar campañas | M6 → 2 |
| HU-41 | Inscribir cliente en campaña | M6 → 3 |
| HU-42 | Consultar inscripciones en ambos sentidos | M6 → 4 |
| HU-43 | Mensajes de rechazo de campañas | M6 → 1/3 |
| HU-44 | Preparar una venta | M7 → 1 |
| HU-45 | Añadir línea envasada | M7 → 2 |
| HU-46 | Añadir línea a granel | M7 → 2 |
| HU-47 | Revisar carrito y total | M7 → 4 |
| HU-48 | Confirmar venta con líneas y total | M7 → 3 |
| HU-49 | Registrar un pago | M7 → 6 |
| HU-50 | Marcar venta pagada con suma exacta | M7 → 7 |
| HU-51 | Consultar ticket por referencia/cliente/fecha | M7 → 5 |
| HU-52 | Proteger líneas y ventas cerradas | M7 → 8 |
| HU-53 | Localizar ticket y línea para devolver | M8 → 1 |
| HU-54 | Devolver producto envasado | M8 → 1 |
| HU-55 | Devolver producto a granel | M8 → 1 |
| HU-56 | Devoluciones parciales sucesivas | M8 → 1 |
| HU-57 | Consultar devoluciones y total reintegrado | M8 → 2 |
| HU-58 | Rechazar devoluciones no permitidas | M8 → 1 |
| HU-59 | Devoluciones simultáneas | Dos ejecuciones, M8 → 1 |
| HU-60 | Abrir incidencia | M9 → 1 |
| HU-61 | Asignar responsable | M9 → 2 |
| HU-62 | Cambiar estado y consultar incidencias | M9 → 3/4 |
| HU-63 | Separar incidencia, supervisor y función | M9 → 4 / M2 → 2 |
| HU-64 | Conservar clientes CSV/JSON | M10 → 1 |
| HU-65 | Conservar pagos de repostaje y `Pagos` | M10 → 1 |
| HU-66 | Comprobar CSV/JSON con datos anteriores | M10 → 2/3 |
| HU-67 | Utilidad Java DDL base de pruebas | M11 → 1 |
| HU-68 | Procedimiento `sp_resumen_ticket` | Aplicación → 6 |
| HU-69 | Verificar triggers y rollback | M11 → 3 |
| HU-70 | Transacción commit / fallo + rollback | M11 → 4 |
| HU-71 | Alta conjunta producto + primer acuerdo | M4 → 5 |
| HU-72 | Catálogo de funciones y extensión | M2 → 7 |
| HU-73 | Bajas ordinarias y cierre de lote | M1/M2/M3/M6/M9 |

---

## 6. Cinco casos de uso (Fase 2 §6)

Las clases y métodos marcados **(previsto)** se crearán en la implementación; los marcados **(existente)** ya están en el repositorio. Los datos citados son los de `sql/03_datos.sql`.

### CU-1 · Alta conjunta de estación con fallo y rollback (HU-01, HU-70)

- **Actor:** usuario de consola (empleado de administración).
- **Precondiciones:** conexión a `gasolinera_verificacion`; no existe `EST-901`; el código de equipo `EQ-001` ya existe en la semilla.
- **Datos de entrada:** estación `EST-901` «Estación Prueba», configuración `CFG-901` serie `T`, número 1, pie «Prueba», y un surtidor `EQ-901`, número visible 1, `GASOLINA`, `OPERATIVO`.

**Flujo principal (éxito):**

1. Menú `M1 → 1`: la consola pide los datos y llama a `ServicioEstacion.altaConjunta` **(previsto)**.
2. El servicio abre transacción con `SoporteTransacciones` **(previsto)** y usa `EstacionRepositoryJDBC.insertarConjunto` **(previsto)**.
3. Se inserta `ESTACION`, luego `CONFIGURACION_FACTURACION` y después `SURTIDOR`; todo con `PreparedStatement`.
4. `commit()`; la opción `M1 → 2` muestra la estación con su ficha y su surtidor.

**Alternativa A — fallo en el último paso (demostración HU-70):**

1. En `M11 → 4` «Provocar fallo», la utilidad inserta primero la estación de prueba y después un surtidor con `codigo_equipo = 'EQ-001'` (duplicado, error MySQL 1062).
2. Salta la excepción; se ejecuta `rollback()`.
3. Resultado: no queda ninguna fila `EST-901` ni configuración ni surtidor; la consulta `M1 → 2` no la encuentra.

**Alternativa B — datos inválidos:** número visible ≤ 0, combustible no permitido o estación sin surtidor se rechazan en Java antes de escribir.

**Resultado:** alta atómica o nada; trazabilidad con `UNIQUE`, `FK`, `CHECK` y transacción.

### CU-2 · Consultar una estación reconstruyendo ficha y surtidores (HU-02)

- **Actor:** usuario de consola.
- **Precondiciones:** base cargada con la semilla; existe la estación 1 `EST-001` «Estación Norte», con configuración `CFG-001` (serie `N`, `siguiente_numero = 101`) y surtidores `EQ-001` (número 1, gasolina) y `EQ-002` (número 2, diésel).

**Flujo principal:**

1. `M1 → 2` «Buscar por código»: se introduce `EST-001`.
2. `ServicioEstacion.buscarPorCodigo` **(previsto)** llama a `EstacionRepositoryJDBC` **(previsto)**.
3. El repositorio ejecuta tres consultas parametrizadas: estación por código, configuración por `id_estacion` y surtidores por `id_estacion` ordenados por `numero_visible`.
4. Se construye primero `Estacion`; después `ConfiguracionFacturacion` y cada `Surtidor` reciben esa misma instancia. Un `Map<Integer, Estacion>` evita duplicar la estación si se reutiliza en otras consultas.
5. La consola muestra ficha y dos surtidores.

**Alternativas:**

- Búsqueda parcial por nombre («Norte»): `WHERE nombre LIKE ?`; si no hay filas, mensaje claro, no excepción.
- Búsqueda por código de configuración (`CFG-001`): `buscarPorCodigoConfiguracion` **(previsto)** devuelve la misma estación.

**Resultado:** un solo objeto `Estacion` en memoria con una configuración y dos surtidores, sin filas repetidas por `JOIN`.

### CU-3 · Confirmar una venta con líneas, total y número de ticket (HU-48)

- **Actor:** cajero.
- **Precondiciones:** estación 1 y empleado 1 existen; cliente 1 existe; productos 1 (`Agua 1 litro`, 1,50) y 4 (`Frutos secos`, granel, 12,00/kg, precisión 3) están `ACTIVO`.
- **Entrada:** 2 unidades del producto 1 y 0,500 kg del producto 4.

**Flujo principal:**

1. `M7 → 1` preparar venta (estación 1, empleado 1, cliente 1): `ServicioVenta.preparar` **(previsto)** crea una `Venta` en memoria **(existente)**.
2. `M7 → 2` añadir líneas: `Venta.agregarLinea` **(existente)** valida modalidad y calcula importes con `Producto.calcularImporte` **(existente)**: línea 1 = 2 × 1,50 = 3,00; línea 2 = 0,500 × 12,00 = 6,00.
3. `M7 → 4` muestra el carrito: total 9,00.
4. `M7 → 3` confirmar: `ServicioVenta.confirmar` **(previsto)** abre transacción, bloquea la configuración de la estación 1, obtiene el siguiente número (decisión **D1**, §8), inserta `VENTA` en `CONFIRMADA` con `importe_total = 9.00`, inserta las dos `LINEA_VENTA` y actualiza el contador; confirma.
5. `M7 → 5` muestra el ticket con sus líneas y precios.

**Alternativas:**

- Carrito vacío: se rechaza antes de abrir transacción.
- Producto `RETIRADO`: `Venta.agregarLinea` **(existente, `Venta.java:54-56`)** lo rechaza.
- Fallo al insertar la segunda línea: `rollback`; no queda venta ni número consumido.
- Referencia duplicada: `uq_venta_ticket` rechaza y la transacción revierte.

**Resultado:** venta `CONFIRMADA`, total coherente con sus líneas y referencia única. La numeración exacta (`N-101` frente al formato histórico `T-2026-0001`) está sujeta a D1.

### CU-4 · Devoluciones simultáneas desde dos ejecuciones (HU-59, con HU-54/56)

- **Actor:** dos cajeros en dos ejecuciones de la aplicación contra `gasolinera_verificacion`.
- **Precondiciones:** venta 1 `T-2026-0001` `PAGADA` (total 23,00). Su línea 2 es el producto 4: 1,500 kg a 12,00 → 18,00. La semilla ya tiene una devolución de 0,500 kg por 6,00 (`DEVOLUCION` ID 3); por tanto, quedan **1,000 kg pendientes** y 12,00 € pendientes de reintegro.
- **Carrera preparada:** cada ejecución intenta devolver **0,600 kg**. Por separado, 0,600 ≤ 1,000 y ambas serían válidas; juntas, 1,200 > 1,000.

**Flujo:**

1. Ambas sesiones abren `M8 → 1`, localizan `T-2026-0001` y eligen la línea 2.
2. Las dos llaman al mismo `ServicioDevolucion.registrar` **(previsto)** (no hay método concurrente paralelo).
3. La primera transacción bloquea `VENTA` y `LINEA_VENTA` con `SELECT ... FOR UPDATE`, reconstruye la devolución previa y aplica `LineaVenta.registrarDevolucion` **(existente, `LineaVenta.java:52-79`)**:
   - cantidad acumulada = 0,500 + 0,600 = 1,100 ≤ 1,500;
   - importe acumulado = `round(18,00 × 1,100 / 1,500, 2)` = 13,20;
   - reintegro = 13,20 − 6,00 ya reintegrados = **7,20**;
   - inserta la devolución y confirma.
4. La segunda sesión se bloquea en el `FOR UPDATE`; cuando la primera confirma, relee: lo devuelto pasa a ser 1,100 kg. Al intentar 0,600, el acumulado sería 1,700 > 1,500 y el servicio/dominio rechaza; se hace `rollback` de su inserción.

**Resultado esperado:** la línea 2 tiene exactamente dos devoluciones (0,500 y 0,600 kg), cantidad total devuelta 1,100 ≤ 1,500 e importe total reintegrado 13,20 ≤ 18,00; no hay filas duplicadas ni sobre-reintegro. `M8 → 2` muestra el total.

**Alternativa de devolución completa:** si se devuelve el total pendiente, el algoritmo usa directamente el importe de la línea para evitar errores de redondeo (`LineaVenta.java:70-73`).

### CU-5 · Cambio de precio, historial y rollback del trigger (HU-69, HU-32)

- **Actor:** responsable de catálogo desde el menú y, en paralelo, el alumno con una herramienta SQL.
- **Precondiciones:** producto 6 «Café en grano» con `precio_venta = 15.50`; existe 1 entrada en `HISTORIAL_PRECIO` (15,00 → 15,50, generada por la semilla).
- **Parte desde la aplicación (`M11 → 3`):**

1. El servicio cambia el precio a 16,00 en una transacción de demostración y consulta el historial: aparece 15,50 → 16,00 con fecha/hora.
2. El modo rollback repite el cambio y revierte: el precio vuelve a 15,50 y la entrada nueva desaparece.
3. Se comprueba que cambiar solo la descripción o guardar el mismo precio no crea historial, y que el ticket 5 sigue mostrando 15,00 en su línea 8.

**Parte desde herramienta SQL:** se siguen los pasos del runbook §7.3, todos dentro de transacciones con `ROLLBACK` para no alterar la semilla.

**Resultado:** el trigger mantiene el historial solo cuando cambia el precio; `ROLLBACK` revierte precio e historial; los triggers de protección rechazan `UPDATE`/`DELETE` sobre el historial con `ERROR 1644` (ya verificado el 2026-12-30, `src/Cambios.md:147`).

---

## 7. Runbook de comprobación

### 7.1 Preparar la base de pruebas (HU-67)

1. Definir en el entorno `GASOLINERA_DB_URL` apuntando a `gasolinera_verificacion`, usuario y contraseña sin guardarlos en Git.
2. Ejecutar el `main` de `UtilidadBaseDatos` con el argumento `preparar`: recrea la base autorizada y carga `01`–`03` y `05`.
3. Para volver al estado inicial: ejecutar con el argumento `restablecer` (equivale a borrar y recrear solo `gasolinera_verificacion`).

La instalación de scripts originales no se modifica; la utilidad adapta en memoria las instrucciones necesarias. No ejecutes esta utilidad con una URL a `gasolinera` o `ra2_botanico`.

### 7.2 Comprobar el procedimiento (HU-68)

Después de preparar la base de pruebas, inicia `gasolinera.Main`, elige CSV o JSON y selecciona la opción 6. Escribe una referencia existente para ver total, cobrado, devuelto y pendiente de devolver. Una referencia desconocida debe mostrarse como no encontrada. La aplicación debe configurarse con la URL de `gasolinera_verificacion`; la comprobación real desde el menú sigue pendiente hasta disponer de una conexión permitida.

### 7.3 Recorrido mínimo del menú por bloques

`M1` estación+surtidor → `M2` empleado/funciones/supervisión → `M3` cliente/lote/tarjeta → `M4/M5` producto/acuerdo → `M6` campaña → `M7` venta/pago/ticket → `M8` devoluciones (incluida la prueba concurrente de CU-4) → `M9` incidencias → `M10` regresión CSV/JSON → `M11` utilidades JDBC.

### 7.4 Verificación manual del trigger con herramienta SQL (Fase 2 §3.7)

Ejecutar contra `gasolinera_verificacion` (el `ROLLBACK` final deja la semilla intacta):

```sql
USE gasolinera_verificacion;

-- Estado inicial esperado: precio 15.50 y 1 historial del producto 6
SELECT id, precio_venta FROM PRODUCTO WHERE id = 6;
SELECT id, precio_anterior, precio_nuevo, fecha_hora
FROM HISTORIAL_PRECIO WHERE id_producto = 6 ORDER BY id;

-- Cambio de precio dentro de una transacción
START TRANSACTION;
UPDATE PRODUCTO SET precio_venta = 16.00 WHERE id = 6;
SELECT precio_anterior, precio_nuevo, fecha_hora
FROM HISTORIAL_PRECIO WHERE id_producto = 6 ORDER BY id DESC LIMIT 1; -- 15.50 -> 16.00
ROLLBACK;

-- Tras rollback: precio 15.50 y sigue habiendo 1 historial
SELECT precio_venta FROM PRODUCTO WHERE id = 6;
SELECT COUNT(*) FROM HISTORIAL_PRECIO WHERE id_producto = 6;

-- Mismo precio y cambio de descripción: no deben crear historial
START TRANSACTION;
UPDATE PRODUCTO SET precio_venta = 15.50 WHERE id = 6;
UPDATE PRODUCTO SET descripcion = 'Cafe en grano (prueba)' WHERE id = 6;
SELECT COUNT(*) FROM HISTORIAL_PRECIO WHERE id_producto = 6; -- sigue 1
ROLLBACK;

-- Protección del historial: ambos deben fallar con ERROR 1644
UPDATE HISTORIAL_PRECIO SET precio_nuevo = 1.00 WHERE id = 1;
DELETE FROM HISTORIAL_PRECIO WHERE id = 1;
```

Comprobación del precio histórico del ticket:

```sql
SELECT l.id, l.precio_unitario, l.importe
FROM LINEA_VENTA l WHERE l.id = 8; -- 15.00 / 15.00 aunque PRODUCTO 6 valga 15.50
```

### 7.4 Regresión CSV/JSON y pruebas

- Ejecutar `mvn test` (hoy fuera de `PATH`; usar el Maven de IntelliJ o la ruta instalada). Deben seguir pasando las 9 pruebas.
- En `M10 → 1` repetir alta/listado/búsqueda de clientes y pago/consulta de pagos; en `M10 → 3` migrar CSV a JSON y comprobar el `backup-json-*`.
- Datos reales que deben permanecer: `clientes.csv`/`clientesJson.json` con IDs 1 y 2; `pagos.csv`/`PagosJson.json` con el pago 1 (`08/02/2002`, 70,00, 40,00, `gasolina`).

### 7.5 Cierre

- Restablecer `gasolinera_verificacion` después de las pruebas que confirmen cambios.
- No ejecutar el menú JDBC contra `gasolinera`; la utilidad lo impide por lista blanca.

---

## 8. Decisiones técnicas que aún necesitan aprobación

El usuario pidió que toda decisión técnica nueva que afecte a arquitectura o integridad se explique y espere aprobación. Quedan dos:

### D1 · Numeración y referencia de los tickets (afecta a HU-48 y HU-51)

- **Problema:** `VENTA.referencia_ticket` es `VARCHAR(40) UNIQUE` (`01_esquema.sql:253,261`); `CONFIGURACION_FACTURACION` tiene `serie_ticket` y `siguiente_numero` (`:26-27`), pero nada incrementa ese contador. Además, la semilla usa referencias `T-2026-0001..0006` mientras que las series de configuración son `N,S,E,O,C` con números `101,201,...`; los datos de ejemplo no siguen ese formato.
- **Opción A (recomendada):** al confirmar, bloquear la fila de configuración, leer `siguiente_numero`, generar `serie + '-' + número` (por ejemplo `N-101`), insertar la venta y actualizar el contador en la misma transacción. Los tickets históricos `T-2026-xxxx` se conservan como datos antiguos. Es la única opción que usa las columnas ya diseñadas y evita duplicados/huecos de concurrencia.
- **Opción B:** generar la referencia solo en Java (contador o UUID) y no usar `siguiente_numero`; más simple, pero deja dos columnas sin función y no cumple el relato de serie/número.
- **Opción C:** numerar con un trigger/procedimiento en MySQL; robusta frente a clientes externos, pero añade lógica en la base (Q2 reservaba los triggers nuevos para autorización expresa).

### D2 · Alcance de la gestión de `FUNCION` (afecta a HU-72)

- **Problema:** los triggers de asignación rechazan cualquier código distinto de `CAJERO`, `EXPENDEDOR`, `RESPONSABLE_TIENDA`, `JEFE_ESTACION` (`02_triggers.sql:149-152,198-201`).
- **Opción A (recomendada para esta entrega):** HU-72 permite consultar el catálogo y crear/modificar/borrar la **definición** de una función en `FUNCION`, pero la asignación de funciones nuevas queda bloqueada con mensaje claro hasta ampliar el modelo; no se tocan triggers.
- **Opción B:** diseñar ya funciones nuevas con sus campos específicos, lo que exige decidir si se reutilizan las 5 columnas actuales o se añaden columnas/tablas, ampliar los dos triggers y la validación de dominio. Es trabajo de ampliación, no de corrección de huecos.

### D3 · Extras de evaluación (no bloquean el núcleo)

- **JUnit de integración (hasta 1,5 puntos):** recomendado hacerlo después del bloque de ventas/devoluciones, contra `gasolinera_verificacion`, con pruebas repetibles e independientes del orden.
- **Swing (hasta 1 punto):** solo si se reutilizan los mismos servicios; no debe duplicar reglas. Decidir al cerrar el núcleo.

---

## 9. Seguimiento de mejoras de la Fase 1 (Fase 2 §2)

Datos tomados de `src/Cambios.md` §2 (único registro con evidencia; no se modifica ese archivo).

| ID | Mejora | Dónde se cambió | Cómo se comprobó | Resultado observado | Estado |
|---|---|---|---|---|---|
| `MF1-01` | La regla de no autosupervisión directa pasó de un `CHECK` incompatible (error 3823) a triggers `trg_empleado_no_autosupervision_bi/bu` | `sql/01_esquema.sql`, `sql/02_triggers.sql` | Creación de triggers en MySQL 8.0.46 el 2026-12-30; falta provocar el rechazo de autosupervisión | Triggers creados sin error; el caso negativo aún no se ejecuta | **Parcialmente verificada** (`Cambios.md:109-116`) |
| `MF1-02` | Coherencia titular/fechas de tarjeta trasladada a triggers `trg_tarjeta_titular_fechas_bi/bu` | `sql/01_esquema.sql`, `sql/02_triggers.sql` | Caso negativo de `04_comprobaciones.sql` el 2026-12-30 | Tarjeta con fecha de asignación anterior a emisión rechazada con `ERROR 1644 (45000)` | **Verificada** (`Cambios.md:118-125`) |
| `MF1-03` | Pago parcial de la venta 3: añadido `PAGO_VENTA` ID 6 (4,00 de 10,00) y consulta en `04` | `sql/03_datos.sql`, `sql/04_comprobaciones.sql` | Carga y consultas sobre `gasolinera_verificacion` el 2026-12-30 | Venta 1 `PAGADA` 23,00/23,00; venta 3 `CONFIRMADA` 10,00/4,00; `pago_venta` = 6 | **Verificada en `gasolinera_verificacion`**; la base `gasolinera` sigue sin ese pago (`Cambios.md:127-134`) |

**Mejoras/comprobaciones pendientes:**

- Provocar el rechazo de autosupervisión directa (`MF1-01`) y los casos de `ASIGNACION_FUNCION` no incluidos en `04_comprobaciones.sql`.
- Pruebas JDBC de Fase 2: bloqueos, transacciones, procedimiento y triggers desde la aplicación.
- Repetir la verificación sobre `gasolinera` o el entorno de entrega solo si el usuario lo autoriza.
- Actualizar `README.md`, `CONTEXT.md`, `arquitectura.md`, `docs/REGLAS_NEGOCIO.md` y `docs/AUDITORIA_IA.odt` cuando el usuario lo autorice.

---

## 10. Propuesta de orden de desarrollo para GitHub Copilot

1. **Fase 0 — Cierre de análisis:** aprobar D1 y D2; registrar en Git el catálogo y esta memoria (Fase 2 §2 pide las HU registradas antes de implementar). Decidir si el cambio previo de `src/Cambios.md` entra en el mismo commit.
2. **Fase A — Cimientos JDBC:** HU-67 y HU-68 están implementadas; falta ejecutar las pruebas de integración MySQL. No se ha iniciado HU-69 ni el CRUD.
3. **Fase B — Lecturas y reconstrucción:** HU-02, HU-08, HU-21 y HU-51 como patrón `Map<Integer, T>`; adaptación mínima de `Venta`, `LineaVenta`, `Devolucion` y `Empleado`.
4. **Fase C — Escrituras por áreas, de menor a mayor riesgo:**
   - Estaciones y surtidores: HU-01, HU-03 a HU-06, HU-73.
   - Personal: HU-07 a HU-16, HU-72.
   - Clientes y tarjetas: HU-17 a HU-24, HU-73.
   - Productos y proveedores: HU-25 a HU-38, HU-71.
   - Campañas e incidencias: HU-39 a HU-43, HU-60 a HU-63, HU-73.
5. **Fase D — Ventas, pagos y devoluciones:** HU-44 a HU-52 (con D1), HU-53 a HU-59 con la prueba concurrente de CU-4.
6. **Fase E — Compatibilidad y demostración:** HU-64 a HU-66 (regresión CSV/JSON y `mvn test`), HU-69 y HU-70.
7. **Fase F — Cierre:** pruebas JUnit de integración (extra), memoria final con resultados reales, actualización autorizada del resto de documentos, commit final y hash para la entrega (Fase 2 §7).

**Criterio de hecho para cada HU:** opción de menú funcionando → servicio con la regla única → repositorio JDBC parametrizado → caso válido y rechazo comprobados sobre `gasolinera_verificacion` → sin regresión de las 9 pruebas.

---

## 11. Checklist de entregables (Fase 2 §6-§8)

- [x] Análisis con `grill-with-docs` y dudas resueltas (Q1–Q8; D1/D2 pendientes).
- [x] Catálogo de HU en Markdown con identificador, apartado, criterios, comprobación, menú y clases.
- [x] Memoria Markdown en el repositorio.
- [x] Cinco casos de uso de cinco HU distintas (§6).
- [x] Seguimiento de mejoras Fase 1 con identificador, cambio, comprobación y resultado (§9).
- [x] HU-67: utilidad JDBC de preparación y restablecimiento, con validación de la base de pruebas.
- [x] HU-68: procedimiento `sp_resumen_ticket`, llamada JDBC y opción en el menú.
- [ ] Evidencia de ejecución de HU-67/HU-68 desde Java contra MySQL; las variables de conexión no están configuradas en este entorno.
- [ ] HU-69, HU-70, CRUD y prueba de concurrencia (no iniciados en este bloque).
- [ ] Registro Git de las HU antes de implementar y commit final con hash.
- [ ] Extras: JUnit de integración (1,5) y Swing (1), si se aprueban.

---

## 12. Fuentes consultadas

- Enunciados: `Caso_Practico_Gasolinera_MySQL_Fase1.md`, `Caso_Practico_Gasolinera_MySQL_Fase2.md` (bóveda Obsidian, solo lectura).
- Repositorio: `AGENTS.md` (raíz), `CONTEXT.md`, `arquitectura.md`, `README.md`.
- Documentos: `docs/HISTORIAS_USUARIO.md`, `docs/REGLAS_NEGOCIO.md`, `docs/MODELO_RELACIONAL.md`, `docs/JUSTIFICACION_MODELO_JAVA.md`.
- Evidencia: `src/Cambios.md` (entradas 2026-11-21 y 2026-12-30, §2 y §3).
- Código: `src/main/java/gasolinera/` (consola, servicios, dominio, modelo, persistencia CSV/JSON/MySQL), `src/test/java/`, `pom.xml`.
- SQL: `sql/01_esquema.sql`, `sql/02_triggers.sql`, `sql/03_datos.sql`, `sql/04_comprobaciones.sql`.
