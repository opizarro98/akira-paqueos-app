package com.akira.parqueos.common.exception;

import lombok.Getter;

/** Violación de una regla de negocio (HTTP 422). */
@Getter
public class ReglaNegocioException extends RuntimeException {

    private final String codigo;

    public ReglaNegocioException(String codigo, String mensaje) {
        super(mensaje);
        this.codigo = codigo;
    }
}
