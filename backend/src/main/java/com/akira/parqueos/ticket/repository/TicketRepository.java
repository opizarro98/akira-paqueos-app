package com.akira.parqueos.ticket.repository;

import com.akira.parqueos.ticket.domain.EstadoTicket;
import com.akira.parqueos.ticket.domain.Ticket;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    boolean existsByParqueaderoIdAndPlacaAndEstadoIn(Long parqueaderoId, String placa, Collection<EstadoTicket> estados);

    @EntityGraph(attributePaths = {"tipoVehiculo", "tarifa", "espacio", "usuarioIngreso", "usuarioSalida", "anuladoPor"})
    Optional<Ticket> findByParqueaderoIdAndNumero(Long parqueaderoId, String numero);

    @EntityGraph(attributePaths = {"tipoVehiculo", "tarifa", "espacio", "usuarioIngreso", "usuarioSalida", "anuladoPor"})
    Optional<Ticket> findByCodigoQr(UUID codigoQr);

    @EntityGraph(attributePaths = {"tipoVehiculo", "tarifa", "espacio", "usuarioIngreso", "usuarioSalida", "anuladoPor"})
    Optional<Ticket> findFirstByParqueaderoIdAndPlacaAndEstadoOrderByFechaIngresoDesc(Long parqueaderoId, String placa,
                                                                                    EstadoTicket estado);

    @EntityGraph(attributePaths = {"parqueadero", "tipoVehiculo", "tarifa", "espacio", "usuarioIngreso",
            "usuarioSalida", "anuladoPor"})
    Optional<Ticket> findDetalleById(Long id);

    @Override
    @EntityGraph(attributePaths = {"tipoVehiculo", "tarifa", "espacio", "usuarioIngreso"})
    Page<Ticket> findAll(Specification<Ticket> spec, Pageable pageable);

    long countByParqueaderoIdAndEstado(Long parqueaderoId, EstadoTicket estado);

    /** Vehículos dentro del parqueadero agrupados por tipo: [id, nombre, icono, cantidad]. */
    @Query("""
            select t.tipoVehiculo.id, t.tipoVehiculo.nombre, t.tipoVehiculo.icono, count(t) from Ticket t
            where t.parqueadero.id = :parqueaderoId and t.estado = com.akira.parqueos.ticket.domain.EstadoTicket.ACTIVO
            group by t.tipoVehiculo.id, t.tipoVehiculo.nombre, t.tipoVehiculo.icono, t.tipoVehiculo.orden
            order by t.tipoVehiculo.orden""")
    List<Object[]> contarActivosPorTipo(@Param("parqueaderoId") Long parqueaderoId);

    boolean existsByTarifaId(Long tarifaId);
}
