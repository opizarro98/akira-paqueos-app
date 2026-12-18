package com.akira.parqueos.common.exception;

/** Autenticación fallida (HTTP 401). */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}
