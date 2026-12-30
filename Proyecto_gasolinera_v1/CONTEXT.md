# Contexto del proyecto — Gasolinera (Fase 1 completada; Fase 2 en curso)

Información factual del caso. Las reglas de trabajo están en el `AGENTS.md` de la raíz del repositorio.

## 1. Enunciado y fase

- Proyecto académico de **Acceso a Datos, 2.º de DAM**.
- Trabajo: **Ampliación de la aplicación de gasolinera con MySQL**.
- **Fase 1:** diseño de datos y preparación del modelo Java. Su enunciado ya no está en `src/`: se conserva en la bóveda Obsidian, en `Acceso a Datos/Gasolinera/Enunciados/Caso_practico_Gasolinera_MySQL_Fase_1.md`.
- **Fase 2 (en curso):** implementación JDBC del catálogo, mejoras de las devoluciones, memoria y comprobaciones. HU-67 y HU-68 ya tienen implementación Java; el CRUD, HU-69/HU-70 y las pruebas de integración MySQL siguen pendientes. El enunciado está en la bóveda, en `Acceso a Datos/Gasolinera/Enunciados/Caso_Practico_Gasolinera_MySQL_Fase2.md`.
- Análisis previo de Fase 2: `docs/HISTORIAS_USUARIO.md` (73 historias `HU-01` a `HU-73`, inventario Java/MySQL, menú propuesto y cobertura de las reglas pendientes). La cobertura implementada todavía se limita a HU-67 y HU-68.
- La aplicación anterior trabaja con las clases `Gasolinera` y `Pagos` y conserva información en **CSV y JSON**. La empresa quiere añadir una persistencia MySQL mediante JDBC sin perder esas alternativas ni sus funcionalidades.
- Se mantiene la separación entre modelo, lógica de aplicación y almacenamiento. Cualquier adaptación debe justificarse y comprobarse contra CSV y JSON.
- El enunciado de Fase 1 no proporcionaba catálogo de tablas ni jerarquía de clases resuelta, y **no pedía diagrama entidad-relación**: las decisiones se dedujeron del relato.

## 2. Estado observado en el repositorio

Según `README.md`, `docs/` y los archivos presentes. No implica que los scripts se hayan ejecutado sobre MySQL.

- Aplicación de consola heredada y persistencias CSV/JSON operativas; las entidades `Clientes` y `Pagos` de `gasolinera.model` siguen siendo las usadas por esa persistencia.
- Modelo de dominio ampliado organizado por áreas: `station`, `staff`, `customer`, `loyalty`, `catalog`, `sales`, `refueling`, `campaign`, `incident`, `pricing` y `shared`.
- `gasolinera.demo.DominioDemo` muestra en memoria productos envasados y a granel, cálculo de importes, rechazo de cantidades no válidas, venta con dos pagos y dos devoluciones parciales. No necesita MySQL.
- Esquema de **21 tablas** con scripts en `sql/`: `01_esquema.sql`, `02_triggers.sql`, `03_datos.sql`, `04_comprobaciones.sql` y `05_procedimiento_resumen_ticket.sql`.
- Documentación: `docs/MODELO_RELACIONAL.md` (diccionario y reglas SQL), `docs/JUSTIFICACION_MODELO_JAVA.md` (decisiones del dominio), `docs/REGLAS_NEGOCIO.md` (garantías y pendientes), `docs/HISTORIAS_USUARIO.md` (catálogo de Fase 2) y `docs/AUDITORIA_IA.odt`.
- Persistencia MySQL en `persistence/mysql`: `ConexionMySQL`, `PruebaConexionMySQL`, `UtilidadBaseDatos` y `LlamadaProcedimiento`. HU-68 llama con JDBC al procedimiento de solo lectura `sp_resumen_ticket`, que entrega el servicio `ServicioVenta` al menú. La URL y el catálogo de esta operación deben ser `gasolinera_verificacion`. Configuración por `GASOLINERA_DB_URL`, `GASOLINERA_DB_USER` y `GASOLINERA_DB_PASSWORD`. **No hay CRUD general MySQL.**
- Skills `grill-with-docs`, `grilling` y `domain-modeling` presentes en `.opencode/skills/` y `.github/skills/`, sin seguimiento en Git todavía. Instaladas después de redactar el catálogo; la nota de `docs/HISTORIAS_USUARIO.md` §0 que dice lo contrario queda pendiente de corregir.

### Mapa de carpetas

| Ruta | Función |
| --- | --- |
| `src/main/java/gasolinera/model` | Entidades heredadas `Clientes` y `Pagos`, conservadas para CSV/JSON. |
| `src/main/java/gasolinera/domain` | Modelo ampliado, dividido por áreas funcionales. |
| `src/main/java/gasolinera/repository` | Contratos heredados y `ResumenTicketRepository` para HU-68. |
| `src/main/java/gasolinera/service` | Gestión heredada y consulta de ticket mediante `ServicioVenta`. |
| `src/main/java/gasolinera/persistence/csv` y `json` | Almacenamiento en archivos. |
| `src/main/java/gasolinera/persistence/mysql` | Conexión, preparación de la base de pruebas y llamada al procedimiento de resumen. |
| `src/main/java/gasolinera/migration` | Migración de CSV a JSON. |
| `src/main/java/gasolinera/demo` | Demostración del modelo nuevo sin base de datos. |
| `sql/` | Esquema, triggers, datos de ejemplo, comprobaciones y procedimiento de resumen. |
| `docs/` | Modelo relacional, reglas de negocio, justificación Java, catálogo de historias de Fase 2 y auditoría de IA. |
| `.github/copilot-instructions.md` | Instrucciones específicas para GitHub Copilot, alineadas con `AGENTS.md` §2. |

## 3. Decisiones de diseño ya tomadas

- **Esquema relacional:** todas las tablas, incluidas asociaciones, asignaciones, líneas e históricos, tienen una clave primaria formada por un único entero autoincremental. Los códigos y números de negocio mantienen su unicidad mediante restricciones, sin ser la clave primaria.
- Las 21 tablas documentadas son: `ESTACION`, `CONFIGURACION_FACTURACION`, `SURTIDOR`, `EMPLEADO`, `FUNCION`, `ASIGNACION_FUNCION`, `CLIENTE`, `LOTE_TARJETA`, `TARJETA`, `PRODUCTO`, `PROVEEDOR`, `ACUERDO_SUMINISTRO`, `CAMPANA`, `INSCRIPCION_CAMPANA`, `VENTA`, `LINEA_VENTA`, `PAGO_VENTA`, `DEVOLUCION`, `INCIDENCIA`, `HISTORIAL_PRECIO` y `PAGO_REPOSTAJE`.
- **Funciones del personal:** `FUNCION` y `ASIGNACION_FUNCION` conservan fecha de inicio, fecha de fin y condiciones de cada periodo. Permiten varias funciones simultáneas de tipos distintos, periodos sin funciones y recuperar una función después; no solapan periodos de una misma función. La supervisión actual se guarda en `EMPLEADO`, sin historial.
- **Modalidades de producto:** jerarquía `Producto` → `ProductoEnvasado` / `ProductoGranel`. Java valida cantidades (enteras para envasados, precisión de pesada para granel) y calcula importes; la modalidad es estable. El precio cobrado se guarda en `LINEA_VENTA`, de modo que cambios posteriores del catálogo no alteran tickets antiguos.
- **Historial de precios:** se implementa con trigger en MySQL en `02_triggers.sql`. Solo registra cambios reales de precio: no registra el alta, ni guardar el mismo precio, ni modificar la descripción. Con InnoDB, un cambio dentro de una transacción que se deshace elimina también su entrada histórica.
- **Compatibilidad:** `Pagos` se conserva sin reinterpretar registros antiguos; los cobros de tienda se modelan por separado (`PagoVenta`). El trigger de precios no sustituye al historial de funciones ni al de ventas/devoluciones.
- El esquema usa InnoDB; algunos `CHECK` se trasladaron a triggers por incompatibilidad declarada con MySQL 8.0.46 (véase `README.md`).

## 4. Reglas pendientes para Fase 2

No deben presentarse como rechazos automáticos actuales. Según `README.md`, `docs/REGLAS_NEGOCIO.md` y `docs/HISTORIAS_USUARIO.md` §3:

HU-68 solo consulta datos existentes; no implementa ni sustituye las reglas de escritura y devolución pendientes descritas abajo.

- Alta conjunta de estación con su configuración y al menos un surtidor; impedir borrar el último surtidor.
- Detección de ciclos indirectos de supervisión.
- Evitar periodos solapados de la misma función para un mismo empleado.
- Garantizar que todo proveedor y todo producto conserven al menos un acuerdo de suministro.
- Confirmar ventas solo con líneas y con total coincidente; marcar como pagada solo si la suma de pagos coincide exactamente.
- Autorizar devoluciones solo sobre ventas pagadas y controlar, también con operaciones simultáneas, cantidad e importe acumulado reintegrado.
- Validar en persistencia la cantidad y precisión de productos a granel en líneas y devoluciones.
- Impedir que las tarjetas emitidas superen las recibidas en el lote.

## 5. Comprobaciones y evidencia

- `README.md` registra 9 pruebas ejecutadas el 22/11/2026. Para HU-68 se compilaron las clases con Java 21 y se ejecutaron 21 pruebas JUnit el 30/12/2026; todas pasaron. Maven no estaba disponible en `PATH`.
- El 30/12/2026 se ejecutaron copias temporales de los scripts `01`–`04` sobre `gasolinera_verificacion` (MySQL 8.0.46) y se comprobó la conexión JDBC a esa base, según `src/Cambios.md` y `docs/AUDITORIA_IA.odt`.
- **Pendiente:** ejecutar `UtilidadBaseDatos preparar/restablecer` y comprobar desde Java la instalación y resultados de `sp_resumen_ticket`. En esta intervención no estaban configuradas las variables JDBC; no se ejecutó SQL ni se modificó ninguna base.
- **Pendiente:** completar la evidencia de intervenciones de IA futuras solo con datos reales.

## 6. Estado de las operaciones JDBC

Recogidas en `docs/HISTORIAS_USUARIO.md` (`HU-01` a `HU-73`), según `README.md` y el enunciado de Fase 2:

1. **Alta transaccional de estación:** estación, configuración de facturación y al menos un surtidor, todo confirmado o nada (`HU-01`, `HU-70`).
2. **Confirmación y cobro de venta:** líneas, precios aplicados, cálculo del total y pagos que han de sumar exactamente ese total (`HU-44` a `HU-52`).
3. **Devolución parcial:** sobre línea de venta pagada, con control de cantidades e importes acumulados y protección frente a concurrencia (`HU-53` a `HU-59`).
4. **Utilidades JDBC:** HU-67 (preparación/restablecimiento de `gasolinera_verificacion`) y HU-68 (`sp_resumen_ticket` llamado mediante `CallableStatement`) están implementadas, pero su ejecución real con la utilidad aún está pendiente. HU-69 (triggers con `ROLLBACK`) y HU-70 (`commit`/`rollback`) siguen pendientes.

Las restantes historias y el CRUD general siguen pendientes. La memoria Markdown y los cinco casos de uso ya están en `docs/MEMORIA_FASE2.md`; falta completar las explicaciones técnicas y actualizar la evidencia conforme se implementen y prueben más bloques.

## 7. Fuentes

- Enunciados en la bóveda Obsidian: `Acceso a Datos/Gasolinera/Enunciados/Caso_practico_Gasolinera_MySQL_Fase_1.md` y `Acceso a Datos/Gasolinera/Enunciados/Caso_Practico_Gasolinera_MySQL_Fase2.md`.
- `AGENTS.md` (raíz), `README.md`, `docs/MODELO_RELACIONAL.md`, `docs/JUSTIFICACION_MODELO_JAVA.md`, `docs/REGLAS_NEGOCIO.md`, `docs/HISTORIAS_USUARIO.md` y scripts de `sql/`.

## 8. Contexto externo (Obsidian)

- Bóveda: **"Segundo Cerebro"** (misma bóveda en casa y en clase; ruta dependiente del equipo).
- **Primera opción:** variable de entorno `OBSIDIAN_SEGUNDO_CEREBRO`. **Alternativa portable:** buscar una carpeta `Segundo Cerebro` que contenga `Inicio.md` y `AGENTS.md`. Si no se localiza, preguntar al usuario.
- Nota de entrada del proyecto: `Acceso a Datos/Gasolinera/Resumen.md`; consultar solo la subnota relevante (`Base de datos.md`, `Modelo Java.md`, `Persistencia.md`, `Errores y soluciones.md` o `Arquitectura.md`).
- Enunciados de Fase 1 y Fase 2: `Acceso a Datos/Gasolinera/Enunciados/`.
- Conceptos reutilizables: `Conocimiento común/`.
- Las notas son contexto complementario. Si contradicen el código o la documentación del repo, manda el repo. No mezclar con la implementación de JDBC RA2.

## 9. Restricciones de acceso a bases de datos

- El único mecanismo permitido para conectar e interactuar con bases de datos es **JDBC (Java Database Connectivity)**.
- Solo se permite utilizar los drivers JDBC oficiales correspondientes al sistema gestor de bases de datos utilizado.
- Queda prohibido utilizar cualquier alternativa a JDBC, incluyendo ORM (Hibernate, JPA), frameworks de persistencia, bibliotecas externas de acceso a datos o cualquier otra tecnología que abstraiga o sustituya JDBC.
- Las operaciones de conexión, consultas, inserciones, modificaciones y eliminaciones deben realizarse utilizando exclusivamente las clases e interfaces de JDBC, como `Connection`, `DriverManager`, `PreparedStatement`, `Statement` y `ResultSet`.
- No introducir dependencias, frameworks ni herramientas adicionales de persistencia sin autorización expresa.
- Mantener la implementación sencilla y adecuada al nivel de un proyecto académico de 2.º DAM.

## 10. Instrucciones de Codex
- Explicaciones de arquitectura: Codex se encargará de explicar la arquitectura del proyecto y cómo se organiza y relaciona cada uno de sus componentes.
- Nivel de explicación: Todas las explicaciones deberán estar adaptadas al nivel de un alumno de 2.º de DAM, utilizando un lenguaje sencillo y explicando los términos técnicos que puedan resultar desconocidos.
- No modificar el código: Codex tendrá únicamente una función explicativa. No deberá crear, modificar ni eliminar código del proyecto.
- Revisión de commits: Codex deberá revisar los commits realizados en el repositorio y explicar qué se ha hecho hasta el momento, qué cambios se han introducido y cuál es el propósito de cada uno.
- Documentación: Todas las explicaciones de arquitectura y los cambios realizados deberán quedar documentados en el archivo arquitectura.md, que se utilizará como documento central para comprender el funcionamiento y la evolución del proyecto.
- Resolución de dudas: Si las explicaciones de Codex no se entienden o necesitan una aclaración, se podrá recurrir a ChatGPT para que explique los conceptos de otra manera, paso a paso y con ejemplos sencillos.