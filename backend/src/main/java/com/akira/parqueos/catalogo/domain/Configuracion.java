package com.akira.parqueos.catalogo.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Parámetro del sistema. parqueaderoId nulo = parámetro global. */
@Getter
@Setter
@Entity
@Table(name = "configuraciones")
public class Configuracion extends AuditableEntity {

    @Column(name = "parqueadero_id")
    private Long parqueaderoId;

    @Column(nullable = false)
    private String clave;

    @Column(nullable = false, columnDefinition = "text")
    private String valor;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_dato", nullable = false)
    private TipoDato tipoDato = TipoDato.STRING;

    private String descripcion;

    @Column(nullable = false)
    private boolean editable = true;
}
