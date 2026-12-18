package com.akira.parqueos.tarifa.repository;

import com.akira.parqueos.tarifa.domain.Tarifa;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TarifaRepository extends JpaRepository<Tarifa, Long> {

    @EntityGraph(attributePaths = {"tipoVehiculo"})
    List<Tarifa> findByParqueaderoIdOrderByTipoVehiculoOrdenAscVigenteDesdeDesc(Long parqueaderoId);

    @EntityGraph(attributePaths = {"tipoVehiculo", "detalles", "parqueadero"})
    Optional<Tarifa> findWithDetallesById(Long id);

    /** Tarifa activa vigente en un instante para un parqueadero y tipo de vehículo. */
    @EntityGraph(attributePaths = {"tipoVehiculo", "detalles"})
    @Query("""
            select t from Tarifa t
            where t.parqueadero.id = :parqueaderoId and t.tipoVehiculo.id = :tipoVehiculoId and t.activo = true
              and t.vigenteDesde <= :instante and (t.vigenteHasta is null or t.vigenteHasta > :instante)""")
    Optional<Tarifa> findVigente(@Param("parqueaderoId") Long parqueaderoId,
                                 @Param("tipoVehiculoId") Long tipoVehiculoId,
                                 @Param("instante") Instant instante);

    /** Tarifas activas sin fecha de fin que empiezan antes del instante (se cierran al crear una nueva). */
    @Query("""
            select t from Tarifa t
            where t.parqueadero.id = :parqueaderoId and t.tipoVehiculo.id = :tipoVehiculoId and t.activo = true
              and t.vigenteHasta is null and t.vigenteDesde < :instante""")
    List<Tarifa> findAbiertasAntesDe(@Param("parqueaderoId") Long parqueaderoId,
                                     @Param("tipoVehiculoId") Long tipoVehiculoId,
                                     @Param("instante") Instant instante);
}
