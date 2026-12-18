package com.akira.parqueos.caja.repository;

import com.akira.parqueos.caja.domain.Caja;
import com.akira.parqueos.caja.domain.EstadoCaja;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CajaRepository extends JpaRepository<Caja, Long>, JpaSpecificationExecutor<Caja> {

    Optional<Caja> findByParqueaderoIdAndUsuarioIdAndEstado(Long parqueaderoId, Long usuarioId, EstadoCaja estado);

    long countByParqueaderoIdAndEstado(Long parqueaderoId, EstadoCaja estado);

    @EntityGraph(attributePaths = {"parqueadero", "usuario"})
    Optional<Caja> findDetalleById(Long id);

    /**
     * Bloquea la sesión de caja hasta el fin de la transacción: cobros, movimientos y cierre
     * de una misma caja se ejecutan en serie y nunca entra un cobro en una caja que se está cerrando.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Caja c where c.id = :id")
    Optional<Caja> bloquear(@Param("id") Long id);

    @Override
    @EntityGraph(attributePaths = {"usuario"})
    Page<Caja> findAll(Specification<Caja> spec, Pageable pageable);
}
