package gasolinera.console;

import gasolinera.domain.sales.ResumenTicket;
import gasolinera.model.Clientes;
import gasolinera.model.Pagos;
import gasolinera.repository.ClienteRepository;
import gasolinera.repository.PagoRepository;
import gasolinera.service.ServicioVenta;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AplicacionConsolaTest {

    @Test
    void opcionDeMenuMuestraResumenSinAbrirConexionReal() throws SQLException {
        ResumenTicket resumen = new ResumenTicket("T-001",
                new BigDecimal("10.00"),
                new BigDecimal("8.00"),
                new BigDecimal("2.00"),
                new BigDecimal("8.00"));
        ServicioVenta servicio = new ServicioVenta(referencia -> Optional.of(resumen));
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        PrintStream salidaOriginal = System.out;

        try (Scanner scanner = new Scanner(new StringReader("6\nT-001\n0\n"));
             PrintStream captura = new PrintStream(salida, true, StandardCharsets.UTF_8)) {
            System.setOut(captura);
            new AplicacionConsola(scanner, clientesVacios(), pagosVacios(), servicio).ejecutar();
        } finally {
            System.setOut(salidaOriginal);
        }

        String texto = salida.toString(StandardCharsets.UTF_8);
        assertTrue(texto.contains("6. Consultar resumen de ticket en MySQL (HU-68)"));
        assertTrue(texto.contains("Referencia: T-001"));
        assertTrue(texto.contains("Importe total: 10.00 €"));
        assertTrue(texto.contains("Pendiente de devolver: 8.00 €"));
    }

    private ClienteRepository clientesVacios() {
        return new ClienteRepository() {
            @Override
            public List<Clientes> buscarClientes() {
                return List.of();
            }

            @Override
            public Optional<Clientes> buscarPorId(int id) {
                return Optional.empty();
            }

            @Override
            public boolean existeMatricula(String matricula) {
                return false;
            }

            @Override
            public Clientes guardar(Clientes cliente) {
                return cliente;
            }

            @Override
            public void reemplazarClientes(List<Clientes> clientes) {
            }
        };
    }

    private PagoRepository pagosVacios() {
        return new PagoRepository() {
            @Override
            public List<Pagos> buscarPagos() {
                return List.of();
            }

            @Override
            public Pagos guardar(Pagos pago) {
                return pago;
            }

            @Override
            public void reemplazarPagos(List<Pagos> pagos) {
            }
        };
    }
}
