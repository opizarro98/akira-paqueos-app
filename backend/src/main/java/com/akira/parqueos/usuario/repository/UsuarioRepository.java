package com.akira.parqueos.usuario.repository;

import com.akira.parqueos.usuario.domain.Usuario;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @Query("select u from Usuario u where lower(u.username) = lower(:login) or lower(u.email) = lower(:login)")
    Optional<Usuario> findByLogin(@Param("login") String login);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
            select u from Usuario u
            where (:q is null or lower(u.username) like lower(concat('%', cast(:q as string), '%'))
                   or lower(u.nombres) like lower(concat('%', cast(:q as string), '%'))
                   or lower(u.apellidos) like lower(concat('%', cast(:q as string), '%'))
                   or lower(u.email) like lower(concat('%', cast(:q as string), '%')))""")
    Page<Usuario> buscar(@Param("q") String q, Pageable pageable);

    /** Usuarios con algún rol en los parqueaderos indicados (para administradores no globales). */
    @Query("""
            select distinct u from Usuario u
            where exists (select 1 from UsuarioRol ur where ur.usuario = u and ur.parqueadero.id in :parqueaderos)
              and (:q is null or lower(u.username) like lower(concat('%', cast(:q as string), '%'))
                   or lower(u.nombres) like lower(concat('%', cast(:q as string), '%'))
                   or lower(u.apellidos) like lower(concat('%', cast(:q as string), '%')))""")
    Page<Usuario> buscarEnParqueaderos(@Param("parqueaderos") Collection<Long> parqueaderos,
                                       @Param("q") String q, Pageable pageable);
}
