package com.akira.parqueos.seguridad;

public final class PoliticaPassword {

    /** Mínimo 8 caracteres, con al menos una letra y un número. */
    public static final String REGEX = "^(?=.*[A-Za-z])(?=.*\\d).{8,100}$";
    public static final String MENSAJE = "La contraseña debe tener al menos 8 caracteres, con letras y números";

    private PoliticaPassword() {
    }
}
