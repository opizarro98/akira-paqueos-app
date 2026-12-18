package com.akira.parqueos.seguridad;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Credenciales de un supervisor que autoriza una operación en nombre del usuario actual. */
public record Autorizacion(@NotBlank @Size(max = 100) String usuario, @NotBlank @Size(max = 100) String password) {
}
