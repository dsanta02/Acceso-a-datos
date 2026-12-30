package gasolinera.domain.sales;

import java.math.BigDecimal;

public record ResumenTicket(
        String referencia,
        BigDecimal importeTotal,
        BigDecimal cobrado,
        BigDecimal devuelto,
        BigDecimal pendienteDevolver) {
}
