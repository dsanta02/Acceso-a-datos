package gasolinera.repository;

import gasolinera.domain.sales.ResumenTicket;

import java.sql.SQLException;
import java.util.Optional;

public interface ResumenTicketRepository {

    Optional<ResumenTicket> consultarPorReferencia(String referencia) throws SQLException;
}
