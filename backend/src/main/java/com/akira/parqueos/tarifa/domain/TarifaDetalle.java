package com.akira.parqueos.tarifa.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tarifa_detalles")
public class TarifaDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tarifa_id", nullable = false)
    private Tarifa tarifa;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_regla", nullable = false)
    private TipoRegla tipoRegla;

    @Column(nullable = false)
    private short orden;

    @Column(name = "minutos_desde", nullable = false)
    private int minutosDesde;

    @Column(name = "minutos_hasta")
    private Integer minutosHasta;

    @Column(name = "unidad_minutos", nullable = false)
    private int unidadMinutos;

    @Column(name = "valor_unidad", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorUnidad;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Redondeo redondeo = Redondeo.ARRIBA;

    @Column(name = "hora_inicio")
    private LocalTime horaInicio;

    @Column(name = "hora_fin")
    private LocalTime horaFin;

    @Column(name = "dias_semana")
    private String diasSemana;

    private String descripcion;
}
