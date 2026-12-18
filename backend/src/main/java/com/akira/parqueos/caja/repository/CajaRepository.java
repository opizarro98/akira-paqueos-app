package com.akira.parqueos.caja.repository;

import com.akira.parqueos.caja.domain.Caja;
import com.akira.parqueos.caja.domain.EstadoCaja;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CajaRepository extends JpaRepository<Caja, Long> {

    Optional<Caja> findByParqueaderoIdAndUsuarioIdAndEstado(Long parqueaderoId, Long usuarioId, EstadoCaja estado);

    long countByParqueaderoIdAndEstado(Long parqueaderoId, EstadoCaja estado);
}
