package com.akira.parqueos.seguridad;

import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.repository.SesionUsuarioRepository;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica peticiones con "Authorization: Bearer". En cada petición verifica que el usuario
 * siga activo y que la sesión no haya sido revocada (cierre de sesión inmediato). Si llega el
 * encabezado X-Parqueadero-Id valida que el usuario tenga acceso a ese parqueadero.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER_PARQUEADERO = "X-Parqueadero-Id";
    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final SesionUsuarioRepository sesionRepository;
    private final CargadorUsuarioAutenticado cargador;
    private final RespuestaErrorSeguridad respuestaError;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER)) {
            chain.doFilter(request, response);
            return;
        }

        Optional<JwtService.TokenAcceso> token = jwtService.validar(header.substring(BEARER.length()));
        Optional<Usuario> usuario = token
                .filter(t -> t.sesionId() != null && sesionRepository.estaActiva(t.sesionId(), Instant.now()))
                .flatMap(t -> usuarioRepository.findById(t.usuarioId()))
                .filter(Usuario::puedeIngresar);
        if (usuario.isEmpty()) {
            respuestaError.escribir(request, response, HttpStatus.UNAUTHORIZED, "No autenticado",
                    "El token es inválido, expiró o la sesión fue cerrada");
            return;
        }

        UsuarioAutenticado principal = cargador.cargar(usuario.get(), token.get().sesionId());

        String parqueaderoHeader = request.getHeader(HEADER_PARQUEADERO);
        if (parqueaderoHeader != null && !parqueaderoHeader.isBlank()) {
            Long parqueaderoId;
            try {
                parqueaderoId = Long.valueOf(parqueaderoHeader.trim());
            } catch (NumberFormatException e) {
                respuestaError.escribir(request, response, HttpStatus.BAD_REQUEST, "Solicitud inválida",
                        "El encabezado " + HEADER_PARQUEADERO + " no es válido");
                return;
            }
            if (!principal.tieneAcceso(parqueaderoId)) {
                respuestaError.escribir(request, response, HttpStatus.FORBIDDEN, "Acceso denegado",
                        "No tiene acceso al parqueadero " + parqueaderoId);
                return;
            }
            principal = principal.conParqueaderoActual(parqueaderoId);
        }

        UsernamePasswordAuthenticationToken auth =
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.authorities());
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator") || path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs");
    }
}
