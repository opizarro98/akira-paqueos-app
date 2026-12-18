package com.akira.parqueos.auth.web;

import com.akira.parqueos.auth.dto.AuthDtos.CambiarPasswordRequest;
import com.akira.parqueos.auth.dto.AuthDtos.LoginRequest;
import com.akira.parqueos.auth.dto.AuthDtos.OlvidoPasswordRequest;
import com.akira.parqueos.auth.dto.AuthDtos.RefreshRequest;
import com.akira.parqueos.auth.dto.AuthDtos.RestablecerPasswordRequest;
import com.akira.parqueos.auth.dto.AuthDtos.SesionResponse;
import com.akira.parqueos.auth.dto.AuthDtos.TokenResponse;
import com.akira.parqueos.auth.dto.AuthDtos.UsuarioActualResponse;
import com.akira.parqueos.auth.service.AuthService;
import com.akira.parqueos.auth.service.RecuperacionPasswordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación", description = "Inicio y cierre de sesión, tokens y contraseñas")
public class AuthController {

    private final AuthService authService;
    private final RecuperacionPasswordService recuperacion;

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Iniciar sesión", description = "Acepta nombre de usuario o correo electrónico")
    public TokenResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Renovar el token de acceso (rota el refresh token)")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return authService.refrescar(req.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar la sesión actual")
    public void logout() {
        authService.logout();
    }

    @GetMapping("/me")
    @Operation(summary = "Usuario actual con sus parqueaderos, roles y permisos")
    public UsuarioActualResponse me() {
        return authService.usuarioActual();
    }

    @PostMapping("/password/cambiar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cambiar la contraseña propia (cierra las demás sesiones)")
    public void cambiarPassword(@Valid @RequestBody CambiarPasswordRequest req) {
        authService.cambiarPassword(req);
    }

    @PostMapping("/password/olvido")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @SecurityRequirements
    @Operation(summary = "Solicitar enlace de recuperación de contraseña por correo")
    public void olvido(@Valid @RequestBody OlvidoPasswordRequest req) {
        recuperacion.solicitar(req.email());
    }

    @PostMapping("/password/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirements
    @Operation(summary = "Restablecer la contraseña con el token recibido por correo")
    public void restablecer(@Valid @RequestBody RestablecerPasswordRequest req) {
        recuperacion.restablecer(req.token(), req.nuevaPassword());
    }

    @GetMapping("/sesiones")
    @Operation(summary = "Sesiones activas del usuario actual")
    public List<SesionResponse> sesiones() {
        return authService.misSesiones();
    }

    @DeleteMapping("/sesiones/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar una sesión propia")
    public void revocarSesion(@PathVariable Long id) {
        authService.revocarMiSesion(id);
    }
}
