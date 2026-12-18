package com.akira.parqueos.auth.dto;

import com.akira.parqueos.seguridad.PoliticaPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Ingrese su usuario o correo") @Size(max = 150) String login,
            @NotBlank(message = "Ingrese su contraseña") @Size(max = 100) String password) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record OlvidoPasswordRequest(@NotBlank @Email @Size(max = 150) String email) {
    }

    public record RestablecerPasswordRequest(
            @NotBlank String token,
            @NotBlank @Pattern(regexp = PoliticaPassword.REGEX, message = PoliticaPassword.MENSAJE) String nuevaPassword) {
    }

    public record CambiarPasswordRequest(
            @NotBlank String passwordActual,
            @NotBlank @Pattern(regexp = PoliticaPassword.REGEX, message = PoliticaPassword.MENSAJE) String nuevaPassword) {
    }

    public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn,
                                UsuarioActualResponse usuario) {
    }

    public record ParqueaderoAcceso(Long id, String codigo, String nombre, Set<String> roles, Set<String> permisos) {
    }

    public record UsuarioActualResponse(Long id, String username, String nombres, String apellidos, String email,
                                        boolean debeCambiarPassword, boolean superAdmin, Set<String> rolesGlobales,
                                        Set<String> permisosGlobales, List<ParqueaderoAcceso> parqueaderos) {
    }

    public record SesionResponse(Long id, String ip, String userAgent, Instant creadoEn, Instant ultimoUso,
                                 Instant expiraEn, boolean actual) {
    }
}
