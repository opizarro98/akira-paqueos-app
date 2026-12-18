package com.akira.parqueos.ticket.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Copia inmutable de la tarifa aplicada a un ticket al momento del ingreso. */
@Getter
@Setter
@Entity
@Immutable
@Table(name = "tickets_tarifas_snapshot")
public class TicketTarifaSnapshot {

    @Id
    @Column(name = "ticket_id")
    private Long ticketId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id")
    private Ticket ticket;

    @Column(name = "tarifa_id", nullable = false)
    private Long tarifaId;

    @Column(name = "tarifa_nombre", nullable = false)
    private String tarifaNombre;

    @Column(name = "tipo_vehiculo_codigo", nullable = false)
    private String tipoVehiculoCodigo;

    @Column(name = "tolerancia_minutos", nullable = false)
    private int toleranciaMinutos;

    @Column(name = "valor_minimo", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorMinimo;

    @Column(name = "tope_diario", precision = 12, scale = 2)
    private BigDecimal topeDiario;

    /** Reglas tarifarias serializadas en JSON. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String detalles;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;
}
