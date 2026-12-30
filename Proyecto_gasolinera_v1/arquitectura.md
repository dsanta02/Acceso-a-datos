# Arquitectura y evolución del proyecto

## Propósito y alcance

Este documento explica cómo se organiza la aplicación de gasolinera, cómo ha evolucionado según los commits disponibles y qué decisiones de diseño se observan en el código y la documentación. Está escrito para facilitar su comprensión en 2.º de DAM.

La Fase 1 de ampliación con MySQL está cerrada y la Fase 2 está en curso. La aplicación antigua de consola y sus persistencias CSV/JSON se conservan. En HU-67 se añadió una utilidad JDBC para preparar la base de pruebas; en HU-68 se añadió una única consulta MySQL de solo lectura mediante procedimiento almacenado. El CRUD general sigue pendiente.

## Cómo se organiza

La aplicación separa las responsabilidades para que cada parte tenga un propósito claro:

| Parte | Responsabilidad | Ejemplo del proyecto |
| --- | --- | --- |
| `gasolinera.console` y `Main` | Interacción con quien usa la aplicación y arranque del flujo heredado. | `AplicacionConsola` presenta las opciones de consola. |
| `gasolinera.service` | Reglas y coordinación de las operaciones de clientes y pagos heredados y la consulta del ticket. | `GestionClientes`, `GestionPagos`, `ServicioVenta`. |
| `gasolinera.repository` | Contratos de almacenamiento para el flujo heredado y el resultado del procedimiento. | `ClienteRepository`, `PagoRepository`, `ResumenTicketRepository`. |
| `gasolinera.model` | Modelos heredados que siguen usando las persistencias de archivos. | `Clientes`, `Pagos`. |
| `gasolinera.persistence.csv` y `.json` | Lectura y escritura de los datos en CSV y JSON. | `Ficheros`, `Jsons`. |
| `gasolinera.migration` | Migración entre los datos CSV y JSON. | `MigraCSVToJson`. |
| `gasolinera.domain` | Modelo ampliado de la gasolinera y sus reglas en memoria, separado por áreas. | `station`, `staff`, `catalog`, `sales`, entre otras. |
| `gasolinera.demo` | Ejemplo ejecutable del dominio ampliado sin base de datos. | `DominioDemo`. |
| `gasolinera.persistence.mysql` | Conexión JDBC protegida, preparación de la base de pruebas y ejecución del procedimiento. | `ConexionMySQL`, `UtilidadBaseDatos`, `LlamadaProcedimiento`. |
| `sql/` | Definición y carga de la base, triggers, datos y procedimiento de resumen. | Esquema de 21 tablas, triggers y `sp_resumen_ticket`. |
| `docs/` | Explicación del diseño, reglas, pendientes y seguimiento. | Modelo relacional, justificación Java y reglas de negocio. |

Un **repositorio** es una pieza que ofrece operaciones de almacenamiento mediante un contrato. En la aplicación antigua existen contratos para clientes y pagos, usados con almacenamiento en archivos. `ResumenTicketRepository` añade el contrato para consultar el resultado de HU-68; no se ha implementado el CRUD de las tablas MySQL.

## Cómo se relacionan las partes

En el flujo heredado, `Main` inicia la aplicación de consola. La consola coordina servicios; estos usan los contratos de repositorio y las implementaciones de persistencia seleccionadas para guardar o recuperar clientes y pagos. Los modelos `Clientes` y `Pagos` permanecen ligados a ese flujo, lo cual evita que el diseño nuevo cambie automáticamente los formatos CSV y JSON existentes.

El modelo `gasolinera.domain` es una ampliación del dominio, no un reemplazo directo de los modelos de archivo. `DominioDemo` crea objetos y ejercita sus reglas en memoria. Por ejemplo, `Producto` se especializa en `ProductoEnvasado` y `ProductoGranel`, que admiten cantidades distintas; `Venta` agrupa líneas y pagos. Esto permite demostrar reglas del dominio sin abrir una conexión.

La parte MySQL tiene tres piezas de distinto tipo. Los scripts de `sql/` describen la base, sus triggers, los datos iniciales y el procedimiento. `UtilidadBaseDatos` carga en orden los scripts de esquema, triggers, datos y procedimiento en `gasolinera_verificacion`; valida URL y catálogo para no ejecutar DDL contra otra base. `LlamadaProcedimiento` ejecuta `{call sp_resumen_ticket(?)}` mediante `CallableStatement` y convierte su `ResultSet` en `ResumenTicket`. El menú llama a `ServicioVenta`, que valida la referencia y gestiona el caso de ticket inexistente. No hay CRUD general ni repositorios MySQL para las 21 tablas.

Esta consulta usa la base de pruebas y no sustituye la persistencia CSV/JSON ni los pagos heredados. El menú existente conserva la elección de CSV o JSON; la consulta MySQL aparece como opción 6 y solo abre la conexión al seleccionarla.

## Áreas del nuevo dominio

Los paquetes bajo `gasolinera.domain` agrupan conceptos relacionados:

- `station`: estación, surtidores y configuración de facturación.
- `staff`: empleados, catálogo de funciones y periodos de asignación.
- `customer` y `loyalty`: clientes, lotes y tarjetas de fidelización.
- `catalog`: productos, modalidades envasada/a granel, proveedores y acuerdos de suministro.
- `sales`: ventas, líneas, medios de pago y devoluciones.
- `refueling`: pagos asociados a repostajes del nuevo dominio.
- `campaign`: campañas e inscripciones de clientes.
- `incident`: incidencias de una estación.
- `pricing`: representación de datos de historial de precios.
- `shared`: conceptos y validaciones compartidas, como combustible.

El modelo no copia necesariamente cada tabla en una clase. Algunas tablas de asociación sí tienen clase cuando guardan datos o comportamiento propios, como `LineaVenta` o `AsignacionFuncion`. Los tipos cerrados se representan con `enum`; por ejemplo, los estados de venta.

## Diseño relacional y reglas

Los scripts `01_esquema.sql` a `04_comprobaciones.sql` separan la creación de tablas, triggers, datos de ejemplo y consultas de comprobación. El esquema documentado tiene 21 tablas. Las tablas usan identificadores técnicos enteros autoincrementales y restricciones para conservar la unicidad de códigos de negocio.

El historial automático de precios se apoya en un trigger de MySQL. Según el diseño, registra cambios reales del precio del producto y no el alta ni una actualización que conserve el mismo precio. El historial SQL es distinto de la clase Java `HistorialPrecio`: la clase representa los datos, mientras que el trigger es el mecanismo que registra el cambio en la base de datos.

Las clases Java validan reglas locales de objetos y de colecciones en memoria. Las claves, restricciones y triggers protegen determinadas reglas en la base de datos. Hay reglas que necesitan operaciones coordinadas o transacciones y quedan para la fase JDBC posterior; por ejemplo, confirmar una venta solo cuando líneas y pagos cuadran, o impedir borrar el último surtidor. La lista y el estado de cada regla se detallan en `docs/REGLAS_NEGOCIO.md` y `docs/MODELO_RELACIONAL.md`.

## Evolución observada en los commits

Se revisó el historial disponible del repositorio, desde septiembre hasta noviembre de 2026. Los mensajes de varios commits iniciales son genéricos («actualizacion»); por eso el resumen se basa también en los archivos y diferencias que esos commits contienen, sin atribuirles intenciones que no constan.

1. **Aplicación heredada y persistencia en archivos — septiembre a octubre.** Los primeros commits construyen y actualizan la aplicación de consola, los modelos de clientes y pagos y las funciones para guardar y recuperar información. Más adelante aparecen las implementaciones CSV/JSON y la migración entre formatos. La arquitectura de esa etapa se centra en mantener los datos en archivos.
2. **Separación de responsabilidades — `56e32dc` (21/11, “Refactorización y preparación de la arquitectura para MySQL”).** Se incorporan o consolidan Maven, contratos de repositorio, servicios, manejo de persistencia y pruebas de integración de archivos. El commit modifica clases de varias capas; su efecto arquitectónico es preparar una estructura donde el almacenamiento se puede sustituir detrás de contratos sin eliminar la persistencia heredada.
3. **Organización por paquetes — `50842a3` (21/11, “actualizacion con IA”).** Las clases se colocan bajo el espacio `gasolinera` y se separan en paquetes como `console`, `model`, `service`, `repository`, `persistence.csv`, `persistence.json` y `migration`. También se reubican pruebas. Esto hace más visible qué función cumple cada grupo de clases.
4. **Dominio ampliado y diseño MySQL — `3aee398` (21/11, “Preparar modelo MySQL y dominio Java”).** Se añaden los paquetes de dominio por áreas, la demostración en memoria, el diseño de 21 tablas y los scripts SQL. También se documentan decisiones del modelo Java y relacional. Este paso crea el diseño de la Fase 1 sin implementar todavía CRUD JDBC.
5. **Cierre documental y conexión manual — `7b47d43` (22/11, “Cerrar Fase 1: corregir demo, documentación y seguimiento”).** Se incorporan `ConexionMySQL` y `PruebaConexionMySQL`, instrucciones de configuración, reglas de negocio, contexto de trabajo y documentación de entrega. La prueba abre y cierra una conexión, pero no ejecuta operaciones de datos. El commit también completa o ajusta el ejemplo del dominio y datos SQL.
6. **Ajustes de entorno del IDE — `c898dd8`, `d9ad0bd` y `7b1eb9b` (22/11).** Se añadió y luego se excluyó la configuración local de dialectos SQL de IntelliJ y se ajustó `.gitignore`. Son cambios de herramientas del desarrollador; no cambian las capas ni las reglas del dominio.
7. **Separación de instrucciones y contextos — `bd98d1a` (24/11, “cambio estructura agentes”).** Las instrucciones comunes se llevan al `AGENTS.md` raíz y se añaden contextos para los proyectos del repositorio. En este proyecto, `CONTEXT.md` resume el estado y, en su sección 9 actual, define el papel explicativo de Codex.
8. **Repositorio JDBC de RA2 — `0e18481` (21/11).** Este commit añade `JDBC_RA2/RA2-JDBC`, un proyecto académico separado con ejemplos SQLite/MySQL. No es una capa de la aplicación de gasolinera y no debe confundirse con su persistencia MySQL.

Los commits intermedios de septiembre y octubre actualizan la aplicación, JSON, migración, README y estructura. No se describen uno por uno porque sus mensajes son genéricos y no se ha identificado en todos ellos una decisión arquitectónica diferenciada. Los cambios de configuración del IDE no se cuentan como cambios del diseño de la aplicación.

## Conversaciones con Copilot

No hay una exportación, historial de chat de IntelliJ ni transcripción de Copilot disponible en los archivos revisados o en esta conversación. Por tanto, no es posible atribuirle propuestas, decisiones o cambios concretos más allá de lo que indiquen los commits. El historial incluye commits con mensajes que mencionan IA, pero un mensaje de commit por sí solo no demuestra qué conversación ocurrió ni qué parte del trabajo hizo Copilot.

En la conversación disponible aquí, el usuario pidió crear un Markdown vacío junto a `CONTEXT.md`, preguntó si el asistente era Codex o ChatGPT y precisó en `CONTEXT.md` la función de Codex: explicar arquitectura y commits en lenguaje adecuado para 2.º de DAM, sin modificar código, y dejar las explicaciones en el documento central `arquitectura.md`. Esta conversación no contiene el intercambio previo del usuario con Copilot. Si se aporta ese chat o un resumen verificable, se puede añadir una sección con sus decisiones y cambios concretos.

## Estado y límites de esta revisión

- HU-67 prepara/restablece la base de pruebas y HU-68 consulta un ticket mediante procedimiento; el CRUD general y HU-69/HU-70 siguen pendientes.
- La compilación de las clases y las 21 pruebas JUnit se ejecutaron para HU-68 con Java 21 y el launcher JUnit disponible localmente; Maven no está en `PATH`.
- La utilidad y el procedimiento no se ejecutaron contra MySQL en esta intervención porque no estaban configuradas las variables JDBC. La prueba de integración y el resultado real desde el menú quedan pendientes.
- Este documento describe el estado observado en el repositorio y su historial; no sustituye las instrucciones de `AGENTS.md` ni el detalle de las decisiones en la documentación especializada.
