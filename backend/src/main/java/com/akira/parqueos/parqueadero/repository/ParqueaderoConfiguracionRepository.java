package com.akira.parqueos.parqueadero.repository;

import com.akira.parqueos.parqueadero.domain.ParqueaderoConfiguracion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParqueaderoConfiguracionRepository extends JpaRepository<ParqueaderoConfiguracion, Long> {
}
