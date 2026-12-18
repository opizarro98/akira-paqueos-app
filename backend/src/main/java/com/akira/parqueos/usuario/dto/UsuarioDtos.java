package com.akira.parqueos.usuario.dto;

import com.akira.parqueos.seguridad.PoliticaPassword;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.domain.UsuarioRol;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class UsuarioDtos {

    private UsuarioDtos() {
    }

    public record AsignacionRol(@NotNull Long rolId, Long parqueaderoId) {
    }

    public record CrearUsuarioRequest(
            @NotBlank @Pattern(regexp = "^[a-zA-Z0-9._-]{3,60}$", message = "Usuario: 3-60 letras, números, . _ -")
            String username,
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(max = 100) String nombres,
            @NotBlank @Size(max = 100) String apellidos,
            @Size(max = 20) String identificacion,
            @Size(max = 30) String telefono,
            @NotBlank @Pattern(regexp = PoliticaPassword.REGEX, message = PoliticaPassword.MENSAJE) String password,
            boolean debeCambiarPassword,
            @NotNull @Size(min = 1, message = "Asigne al menos un rol") List<@Valid AsignacionRol> roles) {
    }

    public record ActualizarUsuarioRequest(
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(max = 100) String nombres,
            @NotBlank @Size(max = 100) String apellidos,
            @Size(max = 20) String identificacion,
            @Size(max = 30) String telefono) {
    }

    public record AsignarRolesRequest(@NotNull List<@Valid AsignacionRol> roles) {
    }

    public record RestablecerPasswordAdminRequest(
            @NotBlank @Pattern(regexp = PoliticaPassword.REGEX, message = PoliticaPassword.MENSAJE) String nuevaPassword) {
    }

    public record RolAsignadoResponse(Long id, Long rolId, String rolCodigo, String rolNombre, Long parqueaderoId,
                                      String parqueaderoNombre, boolean activo) {

        public static RolAsignadoResponse de(UsuarioRol ur) {
            return new RolAsignadoResponse(ur.getId(), ur.getRol().getId(), ur.getRol().getCodigo(),
                    ur.getRol().getNombre(),
                    ur.getParqueadero() == null ? null : ur.getParqueadero().getId(),
                    ur.getParqueadero() == null ? null : ur.getParqueadero().getNombreComercial(), ur.isActivo());
        }
    }

    public record UsuarioResumenResponse(Long id, String username, String email, String nombres, String apellidos,
                                         boolean activo, boolean bloqueado, Instant ultimoAcceso) {

        public static UsuarioResumenResponse de(Usuario u) {
            return new UsuarioResumenResponse(u.getId(), u.getUsername(), u.getEmail(), u.getNombres(),
                    u.getApellidos(), u.isActivo(), u.isBloqueado(), u.getUltimoAcceso());
        }
    }

    public record UsuarioResponse(Long id, String username, String email, String nombres, String apellidos,
                                  String identificacion, String telefono, boolean activo, boolean bloqueado,
                                  int intentosFallidos, boolean debeCambiarPassword, Instant ultimoAcceso,
                                  Instant creadoEn, List<RolAsignadoResponse> roles) {

        public static UsuarioResponse de(Usuario u, List<UsuarioRol> roles) {
            return new UsuarioResponse(u.getId(), u.getUsername(), u.getEmail(), u.getNombres(), u.getApellidos(),
                    u.getIdentificacion(), u.getTelefono(), u.isActivo(), u.isBloqueado(), u.getIntentosFallidos(),
                    u.isDebeCambiarPassword(), u.getUltimoAcceso(), u.getCreadoEn(),
                    roles.stream().map(RolAsignadoResponse::de).toList());
        }
    }
}
