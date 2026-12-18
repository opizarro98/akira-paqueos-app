package com.akira.parqueos.common.exception;

/** El usuario autenticado no tiene acceso al recurso (HTTP 403). */
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
