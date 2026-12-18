package com.akira.parqueos.usuario.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Sesión de un usuario: guarda el hash del refresh token vigente. */
@Getter
@Setter
@Entity
@Table(name = "sesiones_usuario")
public class SesionUsuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "refresh_token_hash", nullable = false)
    private String refreshTokenHash;

    private String ip;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "expira_en", nullable = false)
    private Instant expiraEn;

    @Column(name = "ultimo_uso")
    private Instant ultimoUso;

    @Column(name = "revocado_en")
    private Instant revocadoEn;

    @Column(name = "motivo_revocacion")
    private String motivoRevocacion;

    public boolean estaActiva(Instant ahora) {
        return revocadoEn == null && expiraEn.isAfter(ahora);
    }

    public void revocar(String motivo, Instant ahora) {
        if (revocadoEn == null) {
            revocadoEn = ahora;
            motivoRevocacion = motivo;
        }
    }
}
