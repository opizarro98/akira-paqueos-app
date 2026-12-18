package com.akira.parqueos.parqueadero.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import com.akira.parqueos.empresa.domain.Empresa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "parqueaderos")
public class Parqueadero extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @Column(nullable = false)
    private String codigo;

    @Column(name = "nombre_comercial", nullable = false)
    private String nombreComercial;

    private String ruc;

    @Column(nullable = false)
    private String direccion;

    private String telefono;
    private String email;

    @Column(name = "logo_url")
    private String logoUrl;

    @Column(name = "zona_horaria", nullable = false)
    private String zonaHoraria = "America/Guayaquil";

    @Column(name = "capacidad_total", nullable = false)
    private int capacidadTotal;

    @Column(name = "espacios_disponibles", nullable = false)
    private int espaciosDisponibles;

    @Column(nullable = false)
    private boolean activo = true;

    public int espaciosOcupados() {
        return capacidadTotal - espaciosDisponibles;
    }
}
