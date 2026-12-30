package gasolinera.service;

import gasolinera.domain.sales.ResumenTicket;
import gasolinera.repository.ResumenTicketRepository;

import java.sql.SQLException;
import java.util.Objects;

public final class ServicioVenta {

    private final ResumenTicketRepository resumenTicketRepository;

    public ServicioVenta(ResumenTicketRepository resumenTicketRepository) {
        this.resumenTicketRepository =
                Objects.requireNonNull(resumenTicketRepository, "El repositorio es obligatorio");
    }

    public ResumenTicket resumenTicketProcedimiento(String referencia) throws SQLException {
        if (referencia == null || referencia.isBlank()) {
            throw new IllegalArgumentException("La referencia del ticket no puede estar vacía.");
        }

        String referenciaNormalizada = referencia.trim();
        return resumenTicketRepository.consultarPorReferencia(referenciaNormalizada)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No existe un ticket con la referencia " + referenciaNormalizada + "."));
    }
}
