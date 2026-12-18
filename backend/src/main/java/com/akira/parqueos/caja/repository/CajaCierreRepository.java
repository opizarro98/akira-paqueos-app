package com.akira.parqueos.caja.repository;

import com.akira.parqueos.caja.domain.CajaCierre;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CajaCierreRepository extends JpaRepository<CajaCierre, Long> {

    @EntityGraph(attributePaths = {"usuario", "supervisadoPor"})
    Optional<CajaCierre> findByCajaId(Long cajaId);

    List<CajaCierre> findByCajaIdIn(Collection<Long> cajaIds);
}
