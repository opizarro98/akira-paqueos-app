package com.akira.parqueos.catalogo.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tipos_vehiculo")
public class TipoVehiculo extends AuditableEntity {

    @Column(nullable = false)
    private String codigo;

    @Column(nullable = false)
    private String nombre;

    private String descripcion;
    private String icono;

    @Column(nullable = false)
    private short orden;

    @Column(nullable = false)
    private boolean activo = true;
}
