package com.akira.parqueos.usuario.repository;

import com.akira.parqueos.usuario.domain.UsuarioRol;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRolRepository extends JpaRepository<UsuarioRol, Long> {

    /** Asignaciones activas con rol y permisos ya cargados (una sola consulta). */
    @Query("""
            select distinct ur from UsuarioRol ur
            join fetch ur.rol r
            left join fetch r.permisos
            left join fetch ur.parqueadero
            where ur.usuario.id = :usuarioId and ur.activo = true and r.activo = true""")
    List<UsuarioRol> findActivasConPermisos(@Param("usuarioId") Long usuarioId);

    @Query("""
            select ur from UsuarioRol ur join fetch ur.rol left join fetch ur.parqueadero
            where ur.usuario.id = :usuarioId order by ur.id""")
    List<UsuarioRol> findByUsuarioId(@Param("usuarioId") Long usuarioId);

    @Query("select count(ur) > 0 from UsuarioRol ur where ur.rol.codigo = 'SUPER_ADMIN' and ur.activo = true")
    boolean existeSuperAdmin();
}
