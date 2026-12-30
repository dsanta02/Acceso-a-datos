package gasolinera.persistence.mysql;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UtilidadBaseDatos {

    private static final String BASE_PRUEBAS = "gasolinera_verificacion";
    private static final String BASE_ORIGINAL = "gasolinera";
    private static final List<String> ARCHIVOS_SQL = List.of(
            "01_esquema.sql",
            "02_triggers.sql",
            "03_datos.sql",
            "05_procedimiento_resumen_ticket.sql"
    );
    private static final List<ConteoTabla> CONTEOS_ESPERADOS = List.of(
            new ConteoTabla("ESTACION", 5),
            new ConteoTabla("CONFIGURACION_FACTURACION", 5),
            new ConteoTabla("SURTIDOR", 6),
            new ConteoTabla("EMPLEADO", 6),
            new ConteoTabla("FUNCION", 4),
            new ConteoTabla("ASIGNACION_FUNCION", 7),
            new ConteoTabla("CLIENTE", 6),
            new ConteoTabla("LOTE_TARJETA", 5),
            new ConteoTabla("TARJETA", 7),
            new ConteoTabla("PRODUCTO", 6),
            new ConteoTabla("PROVEEDOR", 5),
            new ConteoTabla("ACUERDO_SUMINISTRO", 8),
            new ConteoTabla("CAMPANA", 5),
            new ConteoTabla("INSCRIPCION_CAMPANA", 6),
            new ConteoTabla("VENTA", 6),
            new ConteoTabla("LINEA_VENTA", 10),
            new ConteoTabla("PAGO_VENTA", 6),
            new ConteoTabla("DEVOLUCION", 3),
            new ConteoTabla("INCIDENCIA", 6),
            new ConteoTabla("HISTORIAL_PRECIO", 1),
            new ConteoTabla("PAGO_REPOSTAJE", 5)
    );
    private static final Pattern DIRECTIVA_DELIMITADOR =
            Pattern.compile("^\\s*DELIMITER\\s+(\\S+)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern USAR_BASE =
            Pattern.compile("^USE\\s+(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CREAR_BASE =
            Pattern.compile("^CREATE\\s+DATABASE\\s+IF\\s+NOT\\s+EXISTS\\s+(`?)([A-Za-z0-9_]+)\\1(.*)$",
                    Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern IDENTIFICADOR_CALIFICADO =
            Pattern.compile("(?i)(?<![A-Za-z0-9_])`?([A-Za-z_][A-Za-z0-9_]*)`?\\s*\\.");

    public static void main(String[] args) {
        if (args.length != 1
                || !args[0].equalsIgnoreCase("preparar")
                && !args[0].equalsIgnoreCase("restablecer")) {
            System.err.println("Uso: UtilidadBaseDatos preparar|restablecer");
            System.exit(2);
            return;
        }

        UtilidadBaseDatos utilidad = new UtilidadBaseDatos();
        try {
            if (args[0].equalsIgnoreCase("preparar")) {
                utilidad.prepararBasePruebas();
            } else {
                utilidad.restablecer();
            }
        } catch (Exception ex) {
            System.err.println("No se pudo preparar la base de pruebas: " + ex.getMessage());
            ex.printStackTrace(System.err);
            System.exit(1);
        }
    }

    public void prepararBasePruebas() throws IOException, SQLException {
        recrearBasePruebas("Preparando");
    }

    public void restablecer() throws IOException, SQLException {
        recrearBasePruebas("Restableciendo");
    }

    static List<String> separarSentencias(String script) throws SQLException {
        List<String> sentencias = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        String delimitador = ";";
        char comilla = 0;
        boolean comentarioBloque = false;

        for (int i = 0; i < script.length();) {
            char caracter = script.charAt(i);

            if (comentarioBloque) {
                if (caracter == '*' && i + 1 < script.length()
                        && script.charAt(i + 1) == '/') {
                    comentarioBloque = false;
                    actual.append(' ');
                    i += 2;
                } else {
                    if (caracter == '\n') {
                        actual.append('\n');
                    }
                    i++;
                }
                continue;
            }

            if (comilla != 0) {
                actual.append(caracter);
                if (caracter == '\\' && comilla != '`' && i + 1 < script.length()) {
                    actual.append(script.charAt(i + 1));
                    i += 2;
                    continue;
                }
                if (caracter == comilla) {
                    if (i + 1 < script.length() && script.charAt(i + 1) == comilla) {
                        actual.append(script.charAt(i + 1));
                        i += 2;
                        continue;
                    }
                    comilla = 0;
                }
                i++;
                continue;
            }

            if ((i == 0 || script.charAt(i - 1) == '\n')
                    && actual.toString().isBlank()) {
                int finLinea = script.indexOf('\n', i);
                if (finLinea < 0) {
                    finLinea = script.length();
                }
                Matcher directiva = DIRECTIVA_DELIMITADOR.matcher(script.substring(i, finLinea));
                if (directiva.matches()) {
                    delimitador = directiva.group(1);
                    i = finLinea;
                    if (i < script.length()) {
                        i++;
                    }
                    continue;
                }
            }

            if (caracter == '#'
                    || caracter == '-' && i + 1 < script.length()
                    && script.charAt(i + 1) == '-'
                    && (i + 2 == script.length()
                    || Character.isWhitespace(script.charAt(i + 2)))) {
                int finLinea = script.indexOf('\n', i);
                if (finLinea < 0) {
                    i = script.length();
                } else {
                    actual.append('\n');
                    i = finLinea + 1;
                }
                continue;
            }

            if (caracter == '/' && i + 1 < script.length()
                    && script.charAt(i + 1) == '*') {
                comentarioBloque = true;
                i += 2;
                continue;
            }

            if (caracter == '\'' || caracter == '"' || caracter == '`') {
                comilla = caracter;
                actual.append(caracter);
                i++;
                continue;
            }

            if (script.startsWith(delimitador, i)) {
                agregarSentencia(sentencias, actual);
                i += delimitador.length();
                continue;
            }

            actual.append(caracter);
            i++;
        }

        if (comilla != 0 || comentarioBloque) {
            throw new SQLException("El script contiene una comilla o comentario sin cerrar");
        }
        agregarSentencia(sentencias, actual);
        return List.copyOf(sentencias);
    }

    private void recrearBasePruebas(String accion) throws IOException, SQLException {
        List<ScriptPreparado> scripts = cargarScripts();
        System.out.println(accion + " la base autorizada " + BASE_PRUEBAS + "...");

        try (Connection conexionServidor =
                     ConexionMySQL.obtenerConexionServidorBasePruebas();
             Statement sentencia = conexionServidor.createStatement()) {
            sentencia.execute("DROP DATABASE IF EXISTS gasolinera_verificacion");
            sentencia.execute("CREATE DATABASE gasolinera_verificacion "
                    + "CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
        }
        System.out.println("Base de pruebas recreada.");

        try (Connection conexion = ConexionMySQL.obtenerConexionBasePruebas()) {
            for (ScriptPreparado script : scripts) {
                ejecutarScript(conexion, script);
                System.out.println(script.nombre() + ": ejecutado ("
                        + script.sentencias().size() + " sentencias).");
            }
            comprobarEstadoInicial(conexion);
        }
        System.out.println("Preparación completada: 21 tablas, 9 triggers, "
                + "1 procedimiento almacenado y "
                + contarFilasEsperadas() + " filas de datos iniciales.");
    }

    private List<ScriptPreparado> cargarScripts() throws IOException, SQLException {
        Path directorioSql = Path.of("sql");
        if (!Files.isDirectory(directorioSql)) {
            throw new IOException("Ejecute la utilidad desde la raíz del proyecto "
                    + "(no se encuentra la carpeta sql).");
        }

        List<ScriptPreparado> scripts = new ArrayList<>();
        for (String nombre : ARCHIVOS_SQL) {
            Path archivo = directorioSql.resolve(nombre);
            String contenido = Files.readString(archivo, StandardCharsets.UTF_8);
            List<String> sentencias = new ArrayList<>();
            for (String sentencia : separarSentencias(contenido)) {
                String adaptada = adaptarSentencia(sentencia);
                if (adaptada != null) {
                    sentencias.add(adaptada);
                }
            }
            scripts.add(new ScriptPreparado(nombre, List.copyOf(sentencias)));
        }
        return List.copyOf(scripts);
    }

    String adaptarSentencia(String sentencia) throws SQLException {
        String sql = sentencia.trim();
        Matcher uso = USAR_BASE.matcher(sql);
        if (uso.matches()) {
            String nombreBase = uso.group(1).trim();
            if (nombreBase.startsWith("`") && nombreBase.endsWith("`")) {
                nombreBase = nombreBase.substring(1, nombreBase.length() - 1);
            }
            if (!BASE_ORIGINAL.equalsIgnoreCase(nombreBase)) {
                throw new SQLException("Se rechazó una instrucción USE ajena a la base "
                        + "original del proyecto.");
            }
            return null;
        }
        if (sql.regionMatches(true, 0, "USE", 0, 3)) {
            throw new SQLException("No se pudo validar una instrucción USE del script.");
        }

        Matcher crear = CREAR_BASE.matcher(sql);
        if (crear.matches()) {
            if (!BASE_ORIGINAL.equalsIgnoreCase(crear.group(2))) {
                throw new SQLException("El esquema intenta crear una base no autorizada.");
            }
            return "CREATE DATABASE IF NOT EXISTS `" + BASE_PRUEBAS + "`" + crear.group(3);
        }
        if (sql.regionMatches(true, 0, "CREATE DATABASE", 0, 15)
                || sql.regionMatches(true, 0, "DROP DATABASE", 0, 13)) {
            throw new SQLException("Se rechazó una instrucción de base de datos no autorizada.");
        }
        if (contieneEsquemaCalificado(sql)) {
            throw new SQLException("Se rechazó una referencia a una base de datos externa.");
        }
        return sql;
    }

    private boolean contieneEsquemaCalificado(String sql) {
        Matcher identificadores = IDENTIFICADOR_CALIFICADO.matcher(quitarCadenas(sql));
        while (identificadores.find()) {
            String nombre = identificadores.group(1);
            if (!nombre.equalsIgnoreCase("NEW") && !nombre.equalsIgnoreCase("OLD")) {
                return true;
            }
        }
        return false;
    }

    private String quitarCadenas(String sql) {
        StringBuilder resultado = new StringBuilder(sql.length());
        char comilla = 0;
        for (int i = 0; i < sql.length(); i++) {
            char caracter = sql.charAt(i);
            if (comilla != 0) {
                resultado.append(' ');
                if (caracter == '\\' && comilla != '`' && i + 1 < sql.length()) {
                    resultado.append(' ');
                    i++;
                } else if (caracter == comilla) {
                    if (i + 1 < sql.length() && sql.charAt(i + 1) == comilla) {
                        resultado.append(' ');
                        i++;
                    } else {
                        comilla = 0;
                    }
                }
            } else if (caracter == '\'' || caracter == '"') {
                comilla = caracter;
                resultado.append(' ');
            } else {
                resultado.append(caracter);
            }
        }
        return resultado.toString();
    }

    private void ejecutarScript(Connection conexion, ScriptPreparado script)
            throws SQLException {
        try (Statement sentencia = conexion.createStatement()) {
            for (int i = 0; i < script.sentencias().size(); i++) {
                try {
                    sentencia.execute(script.sentencias().get(i));
                } catch (SQLException ex) {
                    throw new SQLException("Error en " + script.nombre()
                            + ", sentencia " + (i + 1) + ": " + ex.getMessage(), ex);
                }
            }
        }
    }

    private void comprobarEstadoInicial(Connection conexion) throws SQLException {
        int tablas = consultarEntero(conexion,
                "SELECT COUNT(*) FROM information_schema.tables "
                        + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'");
        if (tablas != 21) {
            throw new SQLException("Se esperaban 21 tablas y se encontraron " + tablas);
        }
        int triggers = consultarEntero(conexion,
                "SELECT COUNT(*) FROM information_schema.triggers "
                        + "WHERE trigger_schema = DATABASE()");
        if (triggers != 9) {
            throw new SQLException("Se esperaban 9 triggers y se encontraron " + triggers);
        }
        int procedimientos = consultarEntero(conexion,
                "SELECT COUNT(*) FROM information_schema.routines "
                        + "WHERE routine_schema = DATABASE() "
                        + "AND routine_type = 'PROCEDURE' "
                        + "AND routine_name = 'sp_resumen_ticket'");
        if (procedimientos != 1) {
            throw new SQLException("Se esperaba el procedimiento sp_resumen_ticket "
                    + "y se encontraron " + procedimientos);
        }

        int filas = 0;
        for (ConteoTabla esperado : CONTEOS_ESPERADOS) {
            int actual = consultarEntero(conexion,
                    "SELECT COUNT(*) FROM `" + esperado.tabla() + "`");
            if (actual != esperado.filas()) {
                throw new SQLException("La tabla " + esperado.tabla() + " contiene "
                        + actual + " filas; se esperaban " + esperado.filas());
            }
            filas += actual;
        }
    }

    private int consultarEntero(Connection conexion, String sql) throws SQLException {
        try (Statement sentencia = conexion.createStatement();
             ResultSet resultado = sentencia.executeQuery(sql)) {
            if (!resultado.next()) {
                throw new SQLException("MySQL no devolvió el resultado esperado.");
            }
            return resultado.getInt(1);
        }
    }

    private int contarFilasEsperadas() {
        return CONTEOS_ESPERADOS.stream().mapToInt(ConteoTabla::filas).sum();
    }

    private static void agregarSentencia(List<String> sentencias, StringBuilder actual) {
        String sql = actual.toString().trim();
        if (!sql.isEmpty()) {
            sentencias.add(sql);
        }
        actual.setLength(0);
    }

    private record ScriptPreparado(String nombre, List<String> sentencias) {
    }

    private record ConteoTabla(String tabla, int filas) {
    }
}
