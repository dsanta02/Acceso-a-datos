package gasolinera;

import gasolinera.domain.sales.ResumenTicket;
import gasolinera.repository.ResumenTicketRepository;
import gasolinera.service.ServicioVenta;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;

class ServicioVentaTest {

    @Test
    void rechazaReferenciaVaciaSinConsultarPersistencia() {
        ServicioVenta servicio = new ServicioVenta(referencia -> {
            throw new AssertionError("No debería consultar el repositorio");
        });

        assertThrows(IllegalArgumentException.class,
                () -> servicio.resumenTicketProcedimiento("  "));
    }

    @Test
    void normalizaReferenciaYDevuelveElResumenRecuperado() throws SQLException {
        ResumenTicket esperado = new ResumenTicket("T-001",
                new BigDecimal("10.00"),
                new BigDecimal("8.00"),
                new BigDecimal("2.00"),
                new BigDecimal("8.00"));
        AtomicReference<String> referenciaConsultada = new AtomicReference<>();
        ResumenTicketRepository repositorio = referencia -> {
            referenciaConsultada.set(referencia);
            return Optional.of(esperado);
        };
        ServicioVenta servicio = new ServicioVenta(repositorio);

        ResumenTicket resultado = servicio.resumenTicketProcedimiento(" T-001 ");

        assertSame(esperado, resultado);
        assertEquals("T-001", referenciaConsultada.get());
    }

    @Test
    void indicaCuandoElTicketNoExiste() {
        ServicioVenta servicio = new ServicioVenta(referencia -> Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> servicio.resumenTicketProcedimiento("T-inexistente"));
    }

    @Test
    void propagaElErrorSqlSinOcultarlo() {
        SQLException errorEsperado = new SQLException("procedimiento no instalado", "42000");
        ServicioVenta servicio = new ServicioVenta(referencia -> {
            throw errorEsperado;
        });

        SQLException error = assertThrows(SQLException.class,
                () -> servicio.resumenTicketProcedimiento("T-001"));

        assertSame(errorEsperado, error);
    }
}
