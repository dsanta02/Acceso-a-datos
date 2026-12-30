package gasolinera.persistence.mysql;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilidadBaseDatosTest {

    @Test
    void urlDeServidorSeObtieneSoloCuandoApuntaALaBaseAutorizada() {
        assertEquals("jdbc:mysql://localhost:3306",
                ConexionMySQL.obtenerUrlServidorBasePruebas(
                        "jdbc:mysql://localhost:3306/gasolinera_verificacion"));

        assertThrows(IllegalArgumentException.class, () ->
                ConexionMySQL.validarUrlBasePruebas(
                        "jdbc:mysql://localhost:3306/gasolinera"));
        assertThrows(IllegalArgumentException.class, () ->
                ConexionMySQL.validarUrlBasePruebas(
                        "jdbc:mysql://localhost:3306/ra2_botanico"));
        assertThrows(IllegalArgumentException.class, () ->
                ConexionMySQL.validarUrlBasePruebas(
                        "jdbc:mysql://localhost:3306/prefijo_gasolinera_verificacion"));
        assertThrows(IllegalArgumentException.class, () ->
                ConexionMySQL.validarUrlBasePruebas(
                        "jdbc:mysql://localhost:3306/gasolinera_verificacion"
                                + "?database=gasolinera"));
        assertThrows(IllegalArgumentException.class, () ->
                ConexionMySQL.validarUrlBasePruebas(
                        "jdbc:mysql://localhost:3306/gasolinera_verificacion"
                                + "?initSQL=DROP%20DATABASE%20gasolinera"));
    }

    @Test
    void parserConservaDelimitadoresDentroDeCadenasYTriggers() throws Exception {
        String script = """
                -- comentario con ; que no termina una sentencia
                INSERT INTO ejemplo VALUES ('texto; con separador');
                DELIMITER //
                CREATE TRIGGER ejemplo_bi BEFORE INSERT ON ejemplo
                FOR EACH ROW
                BEGIN
                    SET @texto = 'otro; separador';
                END//
                DELIMITER ;
                SELECT 1;
                """;

        List<String> sentencias = UtilidadBaseDatos.separarSentencias(script);

        assertEquals(3, sentencias.size());
        assertTrue(sentencias.get(0).contains("'texto; con separador'"));
        assertTrue(sentencias.get(1).contains("SET @texto = 'otro; separador';"));
        assertTrue(sentencias.get(1).endsWith("END"));
        assertEquals("SELECT 1", sentencias.get(2));
    }

    @Test
    void parserLeeLosNueveTriggersDelScriptSinEnviarDirectivasDelCliente() throws Exception {
        String script = Files.readString(Path.of("sql", "02_triggers.sql"),
                StandardCharsets.UTF_8);
        List<String> sentencias = UtilidadBaseDatos.separarSentencias(script);
        long triggers = sentencias.stream()
                .filter(sentencia -> sentencia.regionMatches(true, 0,
                        "CREATE TRIGGER", 0, "CREATE TRIGGER".length()))
                .count();

        assertEquals(9, triggers);
        assertFalse(sentencias.stream().anyMatch(sentencia ->
                sentencia.toUpperCase().startsWith("DELIMITER")));
    }

    @Test
    void esquemaContieneLasVeintiunaTablasEsperadas() throws Exception {
        String script = Files.readString(Path.of("sql", "01_esquema.sql"),
                StandardCharsets.UTF_8);
        long tablas = UtilidadBaseDatos.separarSentencias(script).stream()
                .filter(sentencia -> sentencia.regionMatches(true, 0,
                        "CREATE TABLE", 0, "CREATE TABLE".length()))
                .count();

        assertEquals(21, tablas);
    }

    @Test
    void scriptsDePreparacionSeAdaptanSinDejarCambiosDeBase() throws Exception {
        UtilidadBaseDatos utilidad = new UtilidadBaseDatos();
        boolean creoBasePruebas = false;

        for (String nombre : List.of("01_esquema.sql", "02_triggers.sql", "03_datos.sql",
                "05_procedimiento_resumen_ticket.sql")) {
            String contenido = Files.readString(Path.of("sql", nombre), StandardCharsets.UTF_8);
            List<String> sentencias = UtilidadBaseDatos.separarSentencias(contenido);
            for (String sentencia : sentencias) {
                String adaptada = utilidad.adaptarSentencia(sentencia);
                if (adaptada != null) {
                    assertFalse(adaptada.regionMatches(true, 0, "USE ", 0, 4));
                    assertFalse(adaptada.toUpperCase().startsWith("DELIMITER"));
                    if (adaptada.regionMatches(true, 0, "CREATE DATABASE", 0, 15)) {
                        assertTrue(adaptada.contains("gasolinera_verificacion"));
                        creoBasePruebas = true;
                    }
                }
            }
        }

        assertTrue(creoBasePruebas);
    }

    @Test
    void scriptDelProcedimientoSeDivideParaEjecutarloConJdbc() throws Exception {
        String script = Files.readString(
                Path.of("sql", "05_procedimiento_resumen_ticket.sql"),
                StandardCharsets.UTF_8);

        List<String> sentencias = UtilidadBaseDatos.separarSentencias(script);

        assertEquals(2, sentencias.size());
        assertTrue(sentencias.get(0).startsWith("DROP PROCEDURE IF EXISTS"));
        assertTrue(sentencias.get(1).startsWith("CREATE PROCEDURE sp_resumen_ticket"));
        assertTrue(sentencias.get(1).contains("SUM(importe)"));
        assertTrue(sentencias.get(1).contains("SUM(importe_reintegrado)"));
        assertTrue(sentencias.get(1).endsWith("END"));
        assertFalse(sentencias.stream().anyMatch(sentencia ->
                sentencia.toUpperCase().startsWith("DELIMITER")));
    }

    @Test
    void scriptsSeAdaptanSinPermitirCambiarDeBase() throws Exception {
        UtilidadBaseDatos utilidad = new UtilidadBaseDatos();

        assertNull(utilidad.adaptarSentencia("USE gasolinera"));
        assertEquals("CREATE DATABASE IF NOT EXISTS `gasolinera_verificacion` "
                        + "CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci",
                utilidad.adaptarSentencia("CREATE DATABASE IF NOT EXISTS gasolinera "
                        + "CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"));
        assertThrows(SQLException.class,
                () -> utilidad.adaptarSentencia("USE ra2_botanico"));
        assertThrows(SQLException.class,
                () -> utilidad.adaptarSentencia(
                        "CREATE DATABASE IF NOT EXISTS ra2_botanico"));
        assertThrows(SQLException.class,
                () -> utilidad.adaptarSentencia("DROP DATABASE gasolinera"));
        assertThrows(SQLException.class,
                () -> utilidad.adaptarSentencia("SELECT * FROM ra2_botanico.CLIENTE"));
        assertEquals("SELECT NEW.id FROM EMPLEADO",
                utilidad.adaptarSentencia("SELECT NEW.id FROM EMPLEADO"));
    }
}
