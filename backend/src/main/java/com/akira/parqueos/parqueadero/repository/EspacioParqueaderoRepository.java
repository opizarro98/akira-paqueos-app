package com.akira.parqueos.parqueadero.repository;

import com.akira.parqueos.parqueadero.domain.EspacioParqueadero;
import com.akira.parqueos.parqueadero.domain.EstadoEspacio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EspacioParqueaderoRepository extends JpaRepository<EspacioParqueadero, Long> {

    List<EspacioParqueadero> findByParqueaderoIdOrderByCodigoAsc(Long parqueaderoId);

    Optional<EspacioParqueadero> findByIdAndParqueaderoId(Long id, Long parqueaderoId);

    boolean existsByParqueaderoIdAndCodigo(Long parqueaderoId, String codigo);

    long countByParqueaderoIdAndActivoTrue(Long parqueaderoId);

    long countByParqueaderoIdAndEstado(Long parqueaderoId, EstadoEspacio estado);
}
