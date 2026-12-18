package com.akira.parqueos.parqueadero.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalTime;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@Setter
@Entity
@Table(name = "parqueaderos_configuracion")
@EntityListeners(AuditingEntityListener.class)
public class ParqueaderoConfiguracion {

    @Id
    @Column(name = "parqueadero_id")
    private Long parqueaderoId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parqueadero_id")
    private Parqueadero parqueadero;

    @Column(name = "abierto_24h", nullable = false)
    private boolean abierto24h;

    @Column(name = "hora_apertura")
    private LocalTime horaApertura;

    @Column(name = "hora_cierre")
    private LocalTime horaCierre;

    @Column(name = "tolerancia_salida_min", nullable = false)
    private int toleranciaSalidaMin = 10;

    @Column(name = "prefijo_ticket", nullable = false)
    private String prefijoTicket = "T";

    @Column(name = "prefijo_comprobante", nullable = false)
    private String prefijoComprobante = "C";

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 3)
    private String moneda = "USD";

    @Column(name = "ticket_ancho_mm", nullable = false)
    private short ticketAnchoMm = 80;

    @Column(name = "ticket_mostrar_logo", nullable = false)
    private boolean ticketMostrarLogo = true;

    @Column(name = "ticket_mostrar_qr", nullable = false)
    private boolean ticketMostrarQr = true;

    @Column(name = "ticket_mostrar_barras", nullable = false)
    private boolean ticketMostrarBarras;

    @Column(name = "ticket_mensaje")
    private String ticketMensaje;

    @Column(name = "ticket_pie")
    private String ticketPie;

    @Version
    private Long version;

    @CreatedDate
    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @CreatedBy
    @Column(name = "creado_por", updatable = false)
    private String creadoPor;

    @LastModifiedDate
    @Column(name = "actualizado_en")
    private Instant actualizadoEn;

    @LastModifiedBy
    @Column(name = "actualizado_por")
    private String actualizadoPor;
}
