package com.akira.parqueos.empresa.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "empresas")
public class Empresa extends AuditableEntity {

    @Column(name = "razon_social", nullable = false)
    private String razonSocial;

    @Column(name = "nombre_comercial", nullable = false)
    private String nombreComercial;

    @Column(nullable = false)
    private String ruc;

    private String direccion;
    private String telefono;
    private String email;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(nullable = false)
    private boolean activo = true;
}
