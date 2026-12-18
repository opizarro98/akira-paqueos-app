package com.akira.parqueos.usuario.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.auth.dto.AuthDtos.SesionResponse;
import com.akira.parqueos.common.exception.AccesoDenegadoException;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.repository.ParqueaderoRepository;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import com.akira.parqueos.usuario.domain.AlcanceRol;
import com.akira.parqueos.usuario.domain.Rol;
import com.akira.parqueos.usuario.domain.SesionUsuario;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.domain.UsuarioRol;
import com.akira.parqueos.usuario.dto.UsuarioDtos.ActualizarUsuarioRequest;
import com.akira.parqueos.usuario.dto.UsuarioDtos.AsignacionRol;
import com.akira.parqueos.usuario.dto.UsuarioDtos.CrearUsuarioRequest;
import com.akira.parqueos.usuario.dto.UsuarioDtos.RolAsignadoResponse;
import com.akira.parqueos.usuario.dto.UsuarioDtos.UsuarioResponse;
import com.akira.parqueos.usuario.dto.UsuarioDtos.UsuarioResumenResponse;
import com.akira.parqueos.usuario.repository.RolRepository;
import com.akira.parqueos.usuario.repository.SesionUsuarioRepository;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import com.akira.parqueos.usuario.repository.UsuarioRolRepository;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestión de usuarios. Un administrador de parqueadero solo ve y gestiona usuarios de sus
 * parqueaderos, y solo puede asignar roles de alcance PARQUEADERO en esos parqueaderos.
 */
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private static final String ENTIDAD = "usuarios";

    private final UsuarioRepository usuarioRepository;
    private final UsuarioRolRepository usuarioRolRepository;
    private final RolRepository rolRepository;
    private final ParqueaderoRepository parqueaderoRepository;
    private final SesionUsuarioRepository sesionRepository;
    private final PasswordEncoder passwordEncoder;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public PaginaResponse<UsuarioResumenResponse> listar(String q, Pageable pageable) {
        String filtro = q == null || q.isBlank() ? null : q.trim();
        Page<Usuario> page = contexto.alcance(Permisos.USUARIO_VER)
                .map(ids -> ids.isEmpty() ? Page.<Usuario>empty(pageable)
                        : usuarioRepository.buscarEnParqueaderos(ids, filtro, pageable))
                .orElseGet(() -> usuarioRepository.buscar(filtro, pageable));
        return PaginaResponse.de(page, UsuarioResumenResponse::de);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtener(Long id) {
        Usuario u = buscar(id);
        List<UsuarioRol> roles = usuarioRolRepository.findByUsuarioId(id);
        verificarVisible(roles, Permisos.USUARIO_VER);
        return UsuarioResponse.de(u, roles);
    }

    @Transactional
    public UsuarioResponse crear(CrearUsuarioRequest req) {
        if (usuarioRepository.existsByUsernameIgnoreCase(req.username())) {
            throw new ConflictoException("El nombre de usuario " + req.username() + " ya existe");
        }
        if (usuarioRepository.existsByEmailIgnoreCase(req.email())) {
            throw new ConflictoException("El correo " + req.email() + " ya está registrado");
        }
        List<UsuarioRol> asignaciones = resolverAsignaciones(req.roles());

        Usuario u = new Usuario();
        u.setUsername(req.username().trim().toLowerCase());
        u.setEmail(req.email().trim().toLowerCase());
        u.setNombres(req.nombres().trim());
        u.setApellidos(req.apellidos().trim());
        u.setIdentificacion(req.identificacion());
        u.setTelefono(req.telefono());
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setPasswordCambiadoEn(Instant.now());
        u.setDebeCambiarPassword(req.debeCambiarPassword());
        usuarioRepository.save(u);

        asignaciones.forEach(ur -> ur.setUsuario(u));
        usuarioRolRepository.saveAll(asignaciones);

        UsuarioResponse r = UsuarioResponse.de(u, asignaciones);
        auditoria.registrar(OperacionAuditoria.CREAR, ENTIDAD, u.getId(), contexto.usuario().parqueaderoActual(),
                null, r);
        return r;
    }

    @Transactional
    public UsuarioResponse actualizar(Long id, ActualizarUsuarioRequest req) {
        Usuario u = buscar(id);
        List<UsuarioRol> roles = usuarioRolRepository.findByUsuarioId(id);
        verificarGestionable(u, roles);
        if (usuarioRepository.existsByEmailIgnoreCaseAndIdNot(req.email(), id)) {
            throw new ConflictoException("El correo " + req.email() + " ya está registrado");
        }
        UsuarioResponse antes = UsuarioResponse.de(u, roles);
        u.setEmail(req.email().trim().toLowerCase());
        u.setNombres(req.nombres().trim());
        u.setApellidos(req.apellidos().trim());
        u.setIdentificacion(req.identificacion());
        u.setTelefono(req.telefono());
        usuarioRepository.flush();
        UsuarioResponse despues = UsuarioResponse.de(u, roles);
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, ENTIDAD, id, null, antes, despues);
        return despues;
    }

    @Transactional
    public UsuarioResponse cambiarEstado(Long id, boolean activo) {
        Usuario u = buscar(id);
        List<UsuarioRol> roles = usuarioRolRepository.findByUsuarioId(id);
        verificarGestionable(u, roles);
        if (!activo && u.getId().equals(contexto.usuario().id())) {
            throw new ReglaNegocioException("AUTO_DESACTIVACION", "No puede desactivar su propio usuario");
        }
        u.setActivo(activo);
        if (!activo) {
            sesionRepository.revocarTodas(id, "USUARIO_DESACTIVADO", Instant.now());
        }
        auditoria.registrar(activo ? OperacionAuditoria.ACTIVAR : OperacionAuditoria.DESACTIVAR, ENTIDAD, id, null,
                null, null);
        return UsuarioResponse.de(u, roles);
    }

    @Transactional
    public UsuarioResponse desbloquear(Long id) {
        Usuario u = buscar(id);
        List<UsuarioRol> roles = usuarioRolRepository.findByUsuarioId(id);
        verificarGestionable(u, roles);
        u.setBloqueado(false);
        u.setIntentosFallidos(0);
        auditoria.registrar(OperacionAuditoria.ACTIVAR, ENTIDAD, id, null, null, "Usuario desbloqueado");
        return UsuarioResponse.de(u, roles);
    }

    /** Asigna una contraseña temporal; el usuario deberá cambiarla en el próximo ingreso. */
    @Transactional
    public void restablecerPassword(Long id, String nuevaPassword) {
        Usuario u = buscar(id);
        verificarGestionable(u, usuarioRolRepository.findByUsuarioId(id));
        u.setPasswordHash(passwordEncoder.encode(nuevaPassword));
        u.setPasswordCambiadoEn(Instant.now());
        u.setDebeCambiarPassword(true);
        u.setBloqueado(false);
        u.setIntentosFallidos(0);
        sesionRepository.revocarTodas(id, "PASSWORD_RESTABLECIDA_ADMIN", Instant.now());
        auditoria.registrar(OperacionAuditoria.PASSWORD_CAMBIO, ENTIDAD, id, null, null,
                "Contraseña temporal asignada por administrador");
    }

    /**
     * Reemplaza las asignaciones de roles que el usuario actual puede gestionar.
     * Las asignaciones en parqueaderos fuera de su alcance se conservan intactas.
     */
    @Transactional
    public UsuarioResponse asignarRoles(Long id, List<AsignacionRol> nuevas) {
        Usuario u = buscar(id);
        List<UsuarioRol> actuales = usuarioRolRepository.findByUsuarioId(id);
        verificarGestionable(u, actuales);
        UsuarioAutenticado actor = contexto.usuario();
        if (u.getId().equals(actor.id())) {
            throw new ReglaNegocioException("AUTO_ASIGNACION", "No puede modificar sus propios roles");
        }
        List<UsuarioRol> solicitadas = resolverAsignaciones(nuevas);
        List<RolAsignadoResponse> antes = actuales.stream().map(RolAsignadoResponse::de).toList();

        // Se eliminan las asignaciones gestionables que ya no están en la solicitud
        List<UsuarioRol> aEliminar = actuales.stream()
                .filter(this::puedeGestionarAsignacion)
                .filter(ur -> solicitadas.stream().noneMatch(s -> mismaAsignacion(s, ur)))
                .toList();
        usuarioRolRepository.deleteAll(aEliminar);
        usuarioRolRepository.flush();

        for (UsuarioRol s : solicitadas) {
            boolean existe = actuales.stream().anyMatch(ur -> mismaAsignacion(s, ur));
            if (!existe) {
                s.setUsuario(u);
                usuarioRolRepository.save(s);
            }
        }
        usuarioRolRepository.flush();
        List<UsuarioRol> resultado = usuarioRolRepository.findByUsuarioId(id);
        if (resultado.isEmpty()) {
            throw new ReglaNegocioException("SIN_ROLES", "El usuario debe tener al menos un rol");
        }
        sesionRepository.revocarTodas(id, "CAMBIO_ROLES", Instant.now());
        auditoria.registrar(OperacionAuditoria.CAMBIO_ROLES_USUARIO, ENTIDAD, id, null, antes,
                resultado.stream().map(RolAsignadoResponse::de).toList());
        return UsuarioResponse.de(u, resultado);
    }

    @Transactional(readOnly = true)
    public List<SesionResponse> sesiones(Long id) {
        verificarGestionable(buscar(id), usuarioRolRepository.findByUsuarioId(id));
        Long sesionActual = contexto.usuario().sesionId();
        return sesionRepository.findActivas(id, Instant.now()).stream()
                .map(s -> new SesionResponse(s.getId(), s.getIp(), s.getUserAgent(), s.getCreadoEn(),
                        s.getUltimoUso(), s.getExpiraEn(), s.getId().equals(sesionActual)))
                .toList();
    }

    @Transactional
    public void revocarSesiones(Long id) {
        verificarGestionable(buscar(id), usuarioRolRepository.findByUsuarioId(id));
        sesionRepository.revocarTodas(id, "REVOCADA_POR_ADMIN", Instant.now());
        auditoria.registrar(OperacionAuditoria.SESION_REVOCADA, ENTIDAD, id, null, null, "Todas las sesiones");
    }

    @Transactional
    public void revocarSesion(Long id, Long sesionId) {
        verificarGestionable(buscar(id), usuarioRolRepository.findByUsuarioId(id));
        SesionUsuario s = sesionRepository.findById(sesionId)
                .filter(x -> x.getUsuario().getId().equals(id))
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión", sesionId));
        s.revocar("REVOCADA_POR_ADMIN", Instant.now());
        auditoria.registrar(OperacionAuditoria.SESION_REVOCADA, "sesiones_usuario", sesionId, null, null, null);
    }

    // ------------------------------------------------------------------ reglas de alcance

    private List<UsuarioRol> resolverAsignaciones(List<AsignacionRol> asignaciones) {
        UsuarioAutenticado actor = contexto.usuario();
        Set<String> vistas = new HashSet<>();
        return asignaciones.stream().map(a -> {
            if (!vistas.add(a.rolId() + ":" + a.parqueaderoId())) {
                throw new ReglaNegocioException("ROL_DUPLICADO", "Hay asignaciones de rol duplicadas");
            }
            Rol rol = rolRepository.findById(a.rolId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Rol", a.rolId()));
            if (!rol.isActivo()) {
                throw new ReglaNegocioException("ROL_INACTIVO", "El rol " + rol.getCodigo() + " está inactivo");
            }
            UsuarioRol ur = new UsuarioRol();
            ur.setRol(rol);
            if (rol.getAlcance() == AlcanceRol.GLOBAL) {
                if (a.parqueaderoId() != null) {
                    throw new ReglaNegocioException("ROL_GLOBAL", "El rol " + rol.getCodigo()
                            + " es global y no se asigna a un parqueadero");
                }
                if (!actor.esSuperAdmin()) {
                    throw new AccesoDenegadoException("Solo un SUPER_ADMIN puede asignar roles globales");
                }
            } else {
                if (a.parqueaderoId() == null) {
                    throw new ReglaNegocioException("PARQUEADERO_REQUERIDO", "El rol " + rol.getCodigo()
                            + " requiere indicar el parqueadero");
                }
                contexto.requierePermisoEn(a.parqueaderoId(), Permisos.USUARIO_GESTIONAR);
                Parqueadero p = parqueaderoRepository.findById(a.parqueaderoId())
                        .orElseThrow(() -> new RecursoNoEncontradoException("Parqueadero", a.parqueaderoId()));
                ur.setParqueadero(p);
            }
            return ur;
        }).toList();
    }

    private boolean puedeGestionarAsignacion(UsuarioRol ur) {
        UsuarioAutenticado actor = contexto.usuario();
        if (ur.getParqueadero() == null) {
            return actor.esSuperAdmin();
        }
        return actor.tienePermisoEn(ur.getParqueadero().getId(), Permisos.USUARIO_GESTIONAR);
    }

    private static boolean mismaAsignacion(UsuarioRol a, UsuarioRol b) {
        Long pa = a.getParqueadero() == null ? null : a.getParqueadero().getId();
        Long pb = b.getParqueadero() == null ? null : b.getParqueadero().getId();
        return a.getRol().getId().equals(b.getRol().getId()) && Objects.equals(pa, pb);
    }

    /** El usuario objetivo debe tener algún rol en un parqueadero donde el actor tenga el permiso. */
    private void verificarVisible(List<UsuarioRol> roles, String permiso) {
        UsuarioAutenticado actor = contexto.usuario();
        if (actor.tienePermisoGlobal(permiso)) {
            return;
        }
        Set<Long> alcance = actor.parqueaderosConPermiso(permiso);
        boolean visible = roles.stream()
                .anyMatch(ur -> ur.getParqueadero() != null && alcance.contains(ur.getParqueadero().getId()));
        if (!visible) {
            throw new AccesoDenegadoException("No tiene acceso a este usuario");
        }
    }

    /** Además, un usuario con roles globales solo lo gestiona otro con permiso global. */
    private void verificarGestionable(Usuario u, List<UsuarioRol> roles) {
        verificarVisible(roles, Permisos.USUARIO_GESTIONAR);
        UsuarioAutenticado actor = contexto.usuario();
        boolean objetivoGlobal = roles.stream().anyMatch(ur -> ur.getParqueadero() == null);
        if (objetivoGlobal && !actor.tienePermisoGlobal(Permisos.USUARIO_GESTIONAR)) {
            throw new AccesoDenegadoException("No puede gestionar un usuario con roles globales");
        }
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }
}
