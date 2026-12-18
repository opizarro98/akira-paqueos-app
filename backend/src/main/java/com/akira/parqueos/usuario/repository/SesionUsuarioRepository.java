package com.akira.parqueos.usuario.repository;

import com.akira.parqueos.usuario.domain.SesionUsuario;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SesionUsuarioRepository extends JpaRepository<SesionUsuario, Long> {

    Optional<SesionUsuario> findByRefreshTokenHash(String hash);

    @Query("""
            select s from SesionUsuario s
            where s.usuario.id = :usuarioId and s.revocadoEn is null and s.expiraEn > :ahora
            order by s.creadoEn desc""")
    List<SesionUsuario> findActivas(@Param("usuarioId") Long usuarioId, @Param("ahora") Instant ahora);

    @Query("select count(s) > 0 from SesionUsuario s where s.id = :id and s.revocadoEn is null and s.expiraEn > :ahora")
    boolean estaActiva(@Param("id") Long id, @Param("ahora") Instant ahora);

    @Modifying
    @Query("""
            update SesionUsuario s set s.revocadoEn = :ahora, s.motivoRevocacion = :motivo
            where s.usuario.id = :usuarioId and s.revocadoEn is null""")
    int revocarTodas(@Param("usuarioId") Long usuarioId, @Param("motivo") String motivo, @Param("ahora") Instant ahora);

    @Modifying
    @Query("""
            update SesionUsuario s set s.revocadoEn = :ahora, s.motivoRevocacion = :motivo
            where s.usuario.id = :usuarioId and s.revocadoEn is null and s.id <> :excepto""")
    int revocarOtras(@Param("usuarioId") Long usuarioId, @Param("excepto") Long excepto,
                     @Param("motivo") String motivo, @Param("ahora") Instant ahora);
}
