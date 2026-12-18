package com.akira.parqueos.catalogo.domain;

import com.akira.parqueos.common.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "metodos_pago")
public class MetodoPago extends AuditableEntity {

    @Column(nullable = false)
    private String codigo;

    @Column(nullable = false)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CategoriaMetodoPago categoria;

    @Column(name = "requiere_referencia", nullable = false)
    private boolean requiereReferencia;

    @Column(name = "permite_vuelto", nullable = false)
    private boolean permiteVuelto;

    @Column(nullable = false)
    private short orden;

    @Column(nullable = false)
    private boolean activo = true;
}
