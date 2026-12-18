package com.akira.parqueos.pago.repository;

import com.akira.parqueos.pago.domain.EstadoPago;
import com.akira.parqueos.pago.domain.Pago;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PagoRepository extends JpaRepository<Pago, Long>, JpaSpecificationExecutor<Pago> {

    Optional<Pago> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = {"parqueadero", "ticket", "caja", "descuento", "descuentoAutorizadoPor", "usuario",
            "anuladoPor", "detalles", "detalles.metodoPago"})
    Optional<Pago> findDetalleById(Long id);

    long countByCajaIdAndEstado(Long cajaId, EstadoPago estado);

    @Override
    @EntityGraph(attributePaths = {"ticket", "caja", "descuento", "usuario"})
    Page<Pago> findAll(Specification<Pago> spec, Pageable pageable);
}
