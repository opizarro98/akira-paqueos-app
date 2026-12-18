package com.akira.parqueos.caja.repository;

import com.akira.parqueos.caja.domain.CajaMovimiento;
import com.akira.parqueos.caja.domain.TipoMovimiento;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CajaMovimientoRepository extends JpaRepository<CajaMovimiento, Long> {

    @EntityGraph(attributePaths = {"metodoPago", "movimientoRevertido", "pago", "usuario", "autorizadoPor"})
    List<CajaMovimiento> findByCajaIdOrderByFechaAscIdAsc(Long cajaId);

    List<CajaMovimiento> findByPagoIdAndTipo(Long pagoId, TipoMovimiento tipo);

    boolean existsByMovimientoRevertidoId(Long movimientoId);
}
