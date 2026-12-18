package com.akira.parqueos.parqueadero.domain;

import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "espacios_parqueadero")
public class EspacioParqueadero extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parqueadero_id", nullable = false)
    private Parqueadero parqueadero;

    @Column(nullable = false)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tipo_vehiculo_id")
    private TipoVehiculo tipoVehiculo;

    private String nivel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoEspacio estado = EstadoEspacio.LIBRE;

    @Column(nullable = false)
    private boolean activo = true;
}
