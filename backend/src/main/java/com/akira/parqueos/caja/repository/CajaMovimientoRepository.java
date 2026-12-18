package com.akira.parqueos.caja.repository;

import com.akira.parqueos.caja.domain.CajaMovimiento;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CajaMovimientoRepository extends JpaRepository<CajaMovimiento, Long> {

    List<CajaMovimiento> findByCajaIdOrderByFechaAsc(Long cajaId);
}
