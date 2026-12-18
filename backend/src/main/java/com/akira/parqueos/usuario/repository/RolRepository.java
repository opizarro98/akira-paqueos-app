package com.akira.parqueos.usuario.repository;

import com.akira.parqueos.usuario.domain.Rol;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RolRepository extends JpaRepository<Rol, Long> {

    @EntityGraph(attributePaths = "permisos")
    List<Rol> findAllByOrderByNombreAsc();

    @EntityGraph(attributePaths = "permisos")
    Optional<Rol> findWithPermisosById(Long id);

    Optional<Rol> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);
}
