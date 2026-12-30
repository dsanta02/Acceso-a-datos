package gasolinera.persistence.mysql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ConexionMySQL {

    private static final String BASE_PRUEBAS = "gasolinera_verificacion";
    private static final String PREFIJO_URL_MYSQL = "jdbc:mysql://";
    private static final String VARIABLE_URL = "GASOLINERA_DB_URL";
    private static final String VARIABLE_USUARIO = "GASOLINERA_DB_USER";
    private static final String VARIABLE_PASSWORD = "GASOLINERA_DB_PASSWORD";

    private ConexionMySQL() {
    }

    public static Connection obtenerConexion() throws SQLException {
        Configuracion configuracion = obtenerConfiguracion();
        return DriverManager.getConnection(configuracion.url(),
                configuracion.usuario(), configuracion.password());
    }

    public static Connection obtenerConexionBasePruebas() throws SQLException {
        Configuracion configuracion = obtenerConfiguracion();
        validarUrlBasePruebas(configuracion.url());
        Connection conexion = DriverManager.getConnection(configuracion.url(),
                configuracion.usuario(), configuracion.password());
        return comprobarCatalogo(conexion, BASE_PRUEBAS);
    }

    public static Connection obtenerConexionServidorBasePruebas() throws SQLException {
        Configuracion configuracion = obtenerConfiguracion();
        String urlServidor = obtenerUrlServidorBasePruebas(configuracion.url());
        Connection conexion = DriverManager.getConnection(urlServidor,
                configuracion.usuario(), configuracion.password());
        return comprobarCatalogo(conexion, null);
    }

    static void validarUrlBasePruebas(String url) {
        obtenerUrlServidorBasePruebas(url);
    }

    static String obtenerUrlServidorBasePruebas(String url) {
        if (url == null || !url.startsWith(PREFIJO_URL_MYSQL)) {
            throw new IllegalArgumentException(
                    "La URL JDBC debe usar el formato jdbc:mysql://");
        }

        URI uri;
        try {
            uri = URI.create(url.substring("jdbc:".length()));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("La URL JDBC de MySQL no es válida", ex);
        }

        if (!"mysql".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getHost().isBlank()
                || uri.getRawUserInfo() != null
                || uri.getFragment() != null) {
            throw new IllegalArgumentException(
                    "La URL JDBC debe identificar un servidor MySQL sin credenciales");
        }

        if (!("/" + BASE_PRUEBAS).equals(uri.getRawPath())) {
            throw new IllegalArgumentException(
                    "La URL JDBC debe apuntar exclusivamente a la base "
                            + BASE_PRUEBAS);
        }

        if (uri.getRawQuery() != null) {
            throw new IllegalArgumentException(
                    "La URL de la utilidad no admite parámetros adicionales");
        }

        return PREFIJO_URL_MYSQL + uri.getRawAuthority();
    }

    private static Connection comprobarCatalogo(Connection conexion, String catalogoEsperado)
            throws SQLException {
        try {
            String catalogo = conexion.getCatalog();
            if (catalogoEsperado == null) {
                if (catalogo != null && !catalogo.isBlank()) {
                    throw new SQLException(
                            "La conexión administrativa debe estar abierta sin una base seleccionada");
                }
            } else if (!catalogoEsperado.equals(catalogo)) {
                throw new SQLException(
                        "La conexión no está seleccionada sobre la base autorizada "
                                + catalogoEsperado);
            }
            return conexion;
        } catch (SQLException ex) {
            try {
                conexion.close();
            } catch (SQLException cierre) {
                ex.addSuppressed(cierre);
            }
            throw ex;
        }
    }

    private static Configuracion obtenerConfiguracion() {
        Map<String, String> variables = System.getenv();
        List<String> faltantes = new ArrayList<>();
        String url = obtenerVariable(variables, VARIABLE_URL, faltantes);
        String usuario = obtenerVariable(variables, VARIABLE_USUARIO, faltantes);
        String password = obtenerVariable(variables, VARIABLE_PASSWORD, faltantes);

        if (!faltantes.isEmpty()) {
            throw new IllegalStateException("Faltan variables de entorno requeridas: "
                    + String.join(", ", faltantes));
        }

        return new Configuracion(url, usuario, password);
    }

    private static String obtenerVariable(Map<String, String> variables, String nombre,
                                         List<String> faltantes) {
        String valor = variables.get(nombre);
        if (valor == null || valor.isBlank()) {
            faltantes.add(nombre);
            return null;
        }
        return valor;
    }

    private record Configuracion(String url, String usuario, String password) {
    }
}
