package com.akira.parqueos.catalogo.repository;

import com.akira.parqueos.catalogo.domain.Configuracion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracionRepository extends JpaRepository<Configuracion, Long> {

    List<Configuracion> findByParqueaderoIdIsNullOrderByClaveAsc();

    List<Configuracion> findByParqueaderoIdOrderByClaveAsc(Long parqueaderoId);

    Optional<Configuracion> findByParqueaderoIdIsNullAndClave(String clave);

    Optional<Configuracion> findByParqueaderoIdAndClave(Long parqueaderoId, String clave);
}
