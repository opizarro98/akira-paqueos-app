package com.akira.parqueos.pago.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/** Descuento configurable. parqueaderoId nulo = aplica a todos los parqueaderos. */
@Getter
@Setter
@Entity
@Table(name = "descuentos")
public class Descuento extends AuditableEntity {

    @Column(name = "parqueadero_id")
    private Long parqueaderoId;

    @Column(nullable = false)
    private String codigo;

    @Column(nullable = false)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoDescuento tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "requiere_autorizacion", nullable = false)
    private boolean requiereAutorizacion = true;

    @Column(name = "vigente_desde")
    private Instant vigenteDesde;

    @Column(name = "vigente_hasta")
    private Instant vigenteHasta;

    @Column(nullable = false)
    private boolean activo = true;
}
