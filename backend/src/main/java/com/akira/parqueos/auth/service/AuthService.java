package com.akira.parqueos.auth.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.domain.ResultadoAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.auth.dto.AuthDtos.CambiarPasswordRequest;
import com.akira.parqueos.auth.dto.AuthDtos.LoginRequest;
import com.akira.parqueos.auth.dto.AuthDtos.ParqueaderoAcceso;
import com.akira.parqueos.auth.dto.AuthDtos.SesionResponse;
import com.akira.parqueos.auth.dto.AuthDtos.TokenResponse;
import com.akira.parqueos.auth.dto.AuthDtos.UsuarioActualResponse;
import com.akira.parqueos.catalogo.service.ConfiguracionService;
import com.akira.parqueos.common.exception.CredencialesInvalidasException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.common.util.TokenUtils;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.repository.ParqueaderoRepository;
import com.akira.parqueos.seguridad.CargadorUsuarioAutenticado;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.JwtService;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import com.akira.parqueos.usuario.domain.SesionUsuario;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.repository.SesionUsuarioRepository;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String MSG_CREDENCIALES = "Usuario o contraseña incorrectos";
    private static final String CLAVE_MAX_INTENTOS = "seguridad.max_intentos_login";

    private final UsuarioRepository usuarioRepository;
    private final SesionUsuarioRepository sesionRepository;
    private final ParqueaderoRepository parqueaderoRepository;
    private final SesionService sesionService;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final CargadorUsuarioAutenticado cargador;
    private final ContextoSeguridad contexto;
    private final ConfiguracionService configuracion;
    private final AuditoriaService auditoria;

    /** Hash de referencia para igualar el tiempo de respuesta cuando el usuario no existe. */
    private String hashFicticio;

    /**
     * Inicio de sesión. No revierte la transacción en credenciales inválidas para que
     * el contador de intentos y la auditoría del fallo queden registrados.
     */
    @Transactional(noRollbackFor = CredencialesInvalidasException.class)
    public TokenResponse login(LoginRequest req) {
        String login = req.login().trim();
        Usuario usuario = usuarioRepository.findByLogin(login).orElse(null);

        if (usuario == null) {
            passwordEncoder.matches(req.password(), hashFicticio());
            auditarFallo(null, login, "Usuario inexistente");
            throw new CredencialesInvalidasException(MSG_CREDENCIALES);
        }

        if (!passwordEncoder.matches(req.password(), usuario.getPasswordHash())) {
            registrarIntentoFallido(usuario);
            throw new CredencialesInvalidasException(MSG_CREDENCIALES);
        }

        if (!usuario.puedeIngresar()) {
            auditarFallo(usuario.getId(), usuario.getUsername(), "Usuario inactivo o bloqueado");
            throw new CredencialesInvalidasException("Su usuario está inactivo o bloqueado. Contacte al administrador");
        }

        usuario.setIntentosFallidos(0);
        usuario.setUltimoAcceso(Instant.now());
        SesionService.SesionCreada sesion = sesionService.crear(usuario);

        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.LOGIN).entidad("usuarios").entidadId(usuario.getId())
                .usuarioId(usuario.getId()).username(usuario.getUsername()).build());

        return emitirTokens(usuario, sesion.sesion(), sesion.refreshToken());
    }

    @Transactional
    public TokenResponse refrescar(String refreshToken) {
        SesionUsuario sesion = sesionRepository.findByRefreshTokenHash(TokenUtils.sha256(refreshToken))
                .filter(s -> s.estaActiva(Instant.now()))
                .orElseThrow(() -> new CredencialesInvalidasException("La sesión expiró. Inicie sesión nuevamente"));
        Usuario usuario = sesion.getUsuario();
        if (!usuario.puedeIngresar()) {
            sesion.revocar("USUARIO_INACTIVO", Instant.now());
            throw new CredencialesInvalidasException("Su usuario está inactivo o bloqueado");
        }
        String nuevoRefresh = sesionService.rotar(sesion);
        return emitirTokens(usuario, sesion, nuevoRefresh);
    }

    @Transactional
    public void logout() {
        UsuarioAutenticado u = contexto.usuario();
        sesionRepository.findById(u.sesionId()).ifPresent(s -> s.revocar("LOGOUT", Instant.now()));
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.LOGOUT).entidad("sesiones_usuario").entidadId(u.sesionId()).build());
    }

    @Transactional(readOnly = true)
    public UsuarioActualResponse usuarioActual() {
        UsuarioAutenticado u = contexto.usuario();
        Usuario usuario = usuarioRepository.findById(u.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", u.id()));
        return construirUsuarioActual(usuario, u);
    }

    @Transactional
    public void cambiarPassword(CambiarPasswordRequest req) {
        UsuarioAutenticado u = contexto.usuario();
        Usuario usuario = usuarioRepository.findById(u.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", u.id()));
        if (!passwordEncoder.matches(req.passwordActual(), usuario.getPasswordHash())) {
            throw new ReglaNegocioException("PASSWORD_ACTUAL_INCORRECTA", "La contraseña actual es incorrecta");
        }
        if (passwordEncoder.matches(req.nuevaPassword(), usuario.getPasswordHash())) {
            throw new ReglaNegocioException("PASSWORD_REPETIDA", "La nueva contraseña debe ser distinta a la actual");
        }
        usuario.setPasswordHash(passwordEncoder.encode(req.nuevaPassword()));
        usuario.setPasswordCambiadoEn(Instant.now());
        usuario.setDebeCambiarPassword(false);
        sesionRepository.revocarOtras(usuario.getId(), u.sesionId(), "CAMBIO_PASSWORD", Instant.now());
        auditoria.registrar(OperacionAuditoria.PASSWORD_CAMBIO, "usuarios", usuario.getId(), null, null, null);
    }

    @Transactional(readOnly = true)
    public List<SesionResponse> misSesiones() {
        UsuarioAutenticado u = contexto.usuario();
        return sesionRepository.findActivas(u.id(), Instant.now()).stream()
                .map(s -> new SesionResponse(s.getId(), s.getIp(), s.getUserAgent(), s.getCreadoEn(),
                        s.getUltimoUso(), s.getExpiraEn(), s.getId().equals(u.sesionId())))
                .toList();
    }

    @Transactional
    public void revocarMiSesion(Long sesionId) {
        UsuarioAutenticado u = contexto.usuario();
        SesionUsuario s = sesionRepository.findById(sesionId)
                .filter(x -> x.getUsuario().getId().equals(u.id()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión", sesionId));
        s.revocar("REVOCADA_POR_USUARIO", Instant.now());
        auditoria.registrar(OperacionAuditoria.SESION_REVOCADA, "sesiones_usuario", sesionId, null, null, null);
    }

    private TokenResponse emitirTokens(Usuario usuario, SesionUsuario sesion, String refreshToken) {
        String access = jwtService.generarAccessToken(usuario.getId(), usuario.getUsername(), sesion.getId());
        UsuarioAutenticado principal = cargador.cargar(usuario, sesion.getId());
        return new TokenResponse(access, refreshToken, "Bearer", jwtService.accessTokenSegundos(),
                construirUsuarioActual(usuario, principal));
    }

    private UsuarioActualResponse construirUsuarioActual(Usuario usuario, UsuarioAutenticado u) {
        List<ParqueaderoAcceso> parqueaderos;
        if (u.tieneAccesoGlobal()) {
            parqueaderos = parqueaderoRepository.findAllByOrderByNombreComercialAsc().stream()
                    .filter(Parqueadero::isActivo)
                    .map(p -> new ParqueaderoAcceso(p.getId(), p.getCodigo(), p.getNombreComercial(),
                            u.rolesGlobales(), u.permisosGlobales()))
                    .toList();
        } else {
            parqueaderos = parqueaderoRepository
                    .findByIdInOrderByNombreComercialAsc(u.permisosPorParqueadero().keySet()).stream()
                    .map(p -> new ParqueaderoAcceso(p.getId(), p.getCodigo(), p.getNombreComercial(),
                            u.rolesPorParqueadero().getOrDefault(p.getId(), Set.of()),
                            u.permisosPorParqueadero().getOrDefault(p.getId(), Set.of())))
                    .toList();
        }
        return new UsuarioActualResponse(usuario.getId(), usuario.getUsername(), usuario.getNombres(),
                usuario.getApellidos(), usuario.getEmail(), usuario.isDebeCambiarPassword(), u.esSuperAdmin(),
                u.rolesGlobales(), u.permisosGlobales(), parqueaderos);
    }

    private void registrarIntentoFallido(Usuario usuario) {
        int maxIntentos = configuracion.entero(null, CLAVE_MAX_INTENTOS, 5);
        usuario.setIntentosFallidos(usuario.getIntentosFallidos() + 1);
        auditarFallo(usuario.getId(), usuario.getUsername(), "Contraseña incorrecta (intento "
                + usuario.getIntentosFallidos() + " de " + maxIntentos + ")");
        if (usuario.getIntentosFallidos() >= maxIntentos && !usuario.isBloqueado()) {
            usuario.setBloqueado(true);
            sesionRepository.revocarTodas(usuario.getId(), "USUARIO_BLOQUEADO", Instant.now());
            auditoria.registrar(AuditoriaService.Evento.builder()
                    .operacion(OperacionAuditoria.USUARIO_BLOQUEADO).entidad("usuarios").entidadId(usuario.getId())
                    .usuarioId(usuario.getId()).username(usuario.getUsername())
                    .descripcion("Bloqueado por exceder " + maxIntentos + " intentos fallidos").build());
        }
    }

    private void auditarFallo(Long usuarioId, String username, String motivo) {
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.LOGIN_FALLIDO).entidad("usuarios").entidadId(usuarioId)
                .usuarioId(usuarioId).username(username).descripcion(motivo)
                .resultado(ResultadoAuditoria.FALLO).build());
    }

    private String hashFicticio() {
        if (hashFicticio == null) {
            hashFicticio = passwordEncoder.encode(TokenUtils.generarToken());
        }
        return hashFicticio;
    }
}
