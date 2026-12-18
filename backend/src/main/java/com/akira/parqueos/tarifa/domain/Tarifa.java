package com.akira.parqueos.tarifa.domain;

import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import com.akira.parqueos.common.domain.AuditableEntity;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tarifas")
public class Tarifa extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parqueadero_id", nullable = false)
    private Parqueadero parqueadero;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tipo_vehiculo_id", nullable = false)
    private TipoVehiculo tipoVehiculo;

    @Column(nullable = false)
    private String nombre;

    private String descripcion;

    @Column(name = "tolerancia_minutos", nullable = false)
    private int toleranciaMinutos;

    @Column(name = "valor_minimo", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorMinimo = BigDecimal.ZERO;

    @Column(name = "tope_diario", precision = 12, scale = 2)
    private BigDecimal topeDiario;

    @Column(name = "vigente_desde", nullable = false)
    private Instant vigenteDesde;

    @Column(name = "vigente_hasta")
    private Instant vigenteHasta;

    @Column(nullable = false)
    private boolean activo = true;

    @OneToMany(mappedBy = "tarifa", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC, minutosDesde ASC")
    private List<TarifaDetalle> detalles = new ArrayList<>();

    public void reemplazarDetalles(List<TarifaDetalle> nuevos) {
        detalles.clear();
        nuevos.forEach(d -> {
            d.setTarifa(this);
            detalles.add(d);
        });
    }

    public boolean vigenteEn(Instant instante) {
        return activo && !vigenteDesde.isAfter(instante)
                && (vigenteHasta == null || vigenteHasta.isAfter(instante));
    }
}
