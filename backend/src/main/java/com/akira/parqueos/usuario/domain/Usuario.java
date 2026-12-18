package com.akira.parqueos.usuario.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "usuarios")
public class Usuario extends AuditableEntity {

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String nombres;

    @Column(nullable = false)
    private String apellidos;

    private String identificacion;
    private String telefono;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(nullable = false)
    private boolean bloqueado;

    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;

    @Column(name = "debe_cambiar_password", nullable = false)
    private boolean debeCambiarPassword;

    @Column(name = "ultimo_acceso")
    private Instant ultimoAcceso;

    @Column(name = "password_cambiado_en")
    private Instant passwordCambiadoEn;

    public String nombreCompleto() {
        return nombres + " " + apellidos;
    }

    public boolean puedeIngresar() {
        return activo && !bloqueado;
    }
}
