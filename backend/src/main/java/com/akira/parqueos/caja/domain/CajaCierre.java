package com.akira.parqueos.caja.domain;

import com.akira.parqueos.usuario.domain.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Immutable
@Table(name = "cajas_cierres")
public class CajaCierre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "caja_id", nullable = false)
    private Caja caja;

    @Column(name = "saldo_inicial", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoInicial;

    @Column(name = "total_efectivo", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalEfectivo;

    @Column(name = "total_tarjeta", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalTarjeta;

    @Column(name = "total_transferencia", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalTransferencia;

    @Column(name = "total_otros", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalOtros;

    @Column(name = "total_ingresos_manuales", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalIngresosManuales;

    @Column(name = "total_egresos", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalEgresos;

    @Column(name = "total_retiros", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalRetiros;

    @Column(name = "total_ajustes", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAjustes;

    @Column(name = "saldo_esperado", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoEsperado;

    @Column(name = "saldo_declarado", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoDeclarado;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal diferencia;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detalle_arqueo")
    private String detalleArqueo;

    @Column(name = "cantidad_tickets", nullable = false)
    private int cantidadTickets;

    private String observaciones;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supervisado_por")
    private Usuario supervisadoPor;

    @Column(name = "fecha_cierre", nullable = false)
    private Instant fechaCierre;
}
