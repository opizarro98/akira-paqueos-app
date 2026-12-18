package com.akira.parqueos.cliente.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "clientes")
public class Cliente extends AuditableEntity {

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_identificacion", nullable = false)
    private TipoIdentificacion tipoIdentificacion = TipoIdentificacion.CEDULA;

    @Column(nullable = false)
    private String identificacion;

    @Column(nullable = false)
    private String nombres;

    private String email;
    private String telefono;
    private String direccion;

    @Column(nullable = false)
    private boolean activo = true;
}
