package com.akira.parqueos.caja.repository;

import com.akira.parqueos.caja.domain.CajaCierre;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CajaCierreRepository extends JpaRepository<CajaCierre, Long> {

    Optional<CajaCierre> findByCajaId(Long cajaId);
}
