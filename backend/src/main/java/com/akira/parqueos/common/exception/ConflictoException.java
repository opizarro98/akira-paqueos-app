package com.akira.parqueos.common.exception;

/** El recurso ya existe o el estado actual impide la operación (HTTP 409). */
public class ConflictoException extends RuntimeException {

    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
