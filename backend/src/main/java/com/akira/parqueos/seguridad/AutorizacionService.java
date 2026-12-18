package com.akira.parqueos.seguridad;

import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Autorización de operaciones sensibles (descuentos con autorización, ajustes, descuadres,
 * anulación de pagos). Si el usuario actual tiene el permiso, se autoriza él mismo; si no,
 * debe presentar las credenciales de otro usuario que sí lo tenga en el parqueadero.
 */
@Service
@RequiredArgsConstructor
public class AutorizacionService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final CargadorUsuarioAutenticado cargador;
    private final ContextoSeguridad contexto;

    /** Devuelve el usuario que autoriza la operación o lanza AUTORIZACION_REQUERIDA / AUTORIZACION_INVALIDA. */
    public Usuario autorizar(Autorizacion credenciales, Long parqueaderoId, String permiso, String operacion) {
        UsuarioAutenticado actual = contexto.usuario();
        if (actual.tienePermisoEn(parqueaderoId, permiso)) {
            return usuarioRepository.getReferenceById(actual.id());
        }
        if (credenciales == null) {
            throw new ReglaNegocioException("AUTORIZACION_REQUERIDA",
                    operacion + " requiere la autorización de un supervisor");
        }
        Usuario u = usuarioRepository.findByLogin(credenciales.usuario().trim()).orElse(null);
        if (u == null || !u.puedeIngresar() || !passwordEncoder.matches(credenciales.password(), u.getPasswordHash())) {
            throw new ReglaNegocioException("AUTORIZACION_INVALIDA", "Usuario o contraseña del autorizador incorrectos");
        }
        if (!cargador.cargar(u, null).tienePermisoEn(parqueaderoId, permiso)) {
            throw new ReglaNegocioException("AUTORIZACION_INVALIDA",
                    "El usuario " + u.getUsername() + " no tiene permiso para autorizar esta operación");
        }
        return u;
    }
}
