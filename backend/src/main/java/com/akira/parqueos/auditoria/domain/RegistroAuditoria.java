package com.akira.parqueos.auditoria.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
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
@Table(name = "auditoria")
public class RegistroAuditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant fecha;

    @Column(name = "usuario_id")
    private Long usuarioId;

    private String username;

    @Column(name = "parqueadero_id")
    private Long parqueaderoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OperacionAuditoria operacion;

    private String entidad;

    @Column(name = "entidad_id")
    private String entidadId;

    private String descripcion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "valores_anteriores")
    private String valoresAnteriores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "valores_nuevos")
    private String valoresNuevos;

    private String ip;

    @Column(name = "user_agent")
    private String userAgent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ResultadoAuditoria resultado = ResultadoAuditoria.EXITO;
}
