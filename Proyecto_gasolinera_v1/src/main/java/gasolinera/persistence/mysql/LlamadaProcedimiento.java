package gasolinera.persistence.mysql;

import gasolinera.domain.sales.ResumenTicket;
import gasolinera.repository.ResumenTicketRepository;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public final class LlamadaProcedimiento implements ResumenTicketRepository {

    @Override
    public Optional<ResumenTicket> consultarPorReferencia(String referencia)
            throws SQLException {
        Connection conexion = abrirConexion();
        try (conexion;
             CallableStatement llamada =
                     conexion.prepareCall("{call sp_resumen_ticket(?)}")) {
            llamada.setString(1, referencia);
            try (ResultSet resultado = llamada.executeQuery()) {
                if (!resultado.next()) {
                    return Optional.empty();
                }
                return Optional.of(new ResumenTicket(
                        resultado.getString("referencia"),
                        resultado.getBigDecimal("importe_total"),
                        resultado.getBigDecimal("cobrado"),
                        resultado.getBigDecimal("devuelto"),
                        resultado.getBigDecimal("pendiente_devolver")));
            }
        }
    }

    private Connection abrirConexion() throws SQLException {
        try {
            return ConexionMySQL.obtenerConexionBasePruebas();
        } catch (IllegalStateException ex) {
            throw new SQLException("No se pudo configurar la conexión JDBC: "
                    + ex.getMessage(), ex);
        }
    }
}
