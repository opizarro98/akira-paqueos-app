package com.akira.parqueos.usuario.repository;

import com.akira.parqueos.usuario.domain.Permiso;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermisoRepository extends JpaRepository<Permiso, Long> {

    List<Permiso> findAllByOrderByModuloAscCodigoAsc();
}
