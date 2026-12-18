package com.akira.parqueos.ticket.repository;

import com.akira.parqueos.ticket.domain.EstadoTicket;
import com.akira.parqueos.ticket.domain.Ticket;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    boolean existsByParqueaderoIdAndPlacaAndEstado(Long parqueaderoId, String placa, EstadoTicket estado);

    Optional<Ticket> findByParqueaderoIdAndNumero(Long parqueaderoId, String numero);

    Optional<Ticket> findByCodigoQr(UUID codigoQr);

    long countByParqueaderoIdAndEstado(Long parqueaderoId, EstadoTicket estado);

    boolean existsByTarifaId(Long tarifaId);
}
