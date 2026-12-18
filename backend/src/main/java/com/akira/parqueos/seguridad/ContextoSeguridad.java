package com.akira.parqueos.seguridad;

import com.akira.parqueos.common.exception.AccesoDenegadoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import java.util.Optional;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Punto único para consultar el usuario actual y verificar el acceso a parqueaderos.
 * Los servicios lo usan además de @PreAuthorize: el permiso debe existir en el parqueadero concreto.
 */
@Component
public class ContextoSeguridad {

    public Optional<UsuarioAutenticado> usuarioOpcional() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u ? Optional.of(u) : Optional.empty();
    }

    public UsuarioAutenticado usuario() {
        return usuarioOpcional().orElseThrow(() -> new AccesoDenegadoException("No autenticado"));
    }

    /** Parqueadero seleccionado en el encabezado X-Parqueadero-Id; obligatorio. */
    public Long parqueaderoActual() {
        Long id = usuario().parqueaderoActual();
        if (id == null) {
            throw new ReglaNegocioException("PARQUEADERO_REQUERIDO",
                    "Debe seleccionar un parqueadero (encabezado " + JwtAuthenticationFilter.HEADER_PARQUEADERO + ")");
        }
        return id;
    }

    /** Verifica que el usuario tenga el permiso en el parqueadero indicado. */
    public void requierePermisoEn(Long parqueaderoId, String permiso) {
        if (!usuario().tienePermisoEn(parqueaderoId, permiso)) {
            throw new AccesoDenegadoException("No tiene permiso " + permiso + " en el parqueadero " + parqueaderoId);
        }
    }

    /** Verifica un permiso de alcance global (recursos compartidos por todo el sistema). */
    public void requierePermisoGlobal(String permiso) {
        if (!usuario().tienePermisoGlobal(permiso)) {
            throw new AccesoDenegadoException("La operación requiere el permiso global " + permiso);
        }
    }

    public void requiereAcceso(Long parqueaderoId) {
        if (!usuario().tieneAcceso(parqueaderoId)) {
            throw new AccesoDenegadoException("No tiene acceso al parqueadero " + parqueaderoId);
        }
    }

    /**
     * Parqueaderos donde el usuario tiene el permiso. Vacío => acceso global (todos).
     */
    public Optional<Set<Long>> alcance(String permiso) {
        UsuarioAutenticado u = usuario();
        return u.tienePermisoGlobal(permiso) ? Optional.empty() : Optional.of(u.parqueaderosConPermiso(permiso));
    }
}
