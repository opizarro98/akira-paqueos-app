package com.akira.parqueos.usuario.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.usuario.domain.Permiso;
import com.akira.parqueos.usuario.domain.Rol;
import com.akira.parqueos.usuario.dto.RolDtos.PermisoResponse;
import com.akira.parqueos.usuario.dto.RolDtos.RolRequest;
import com.akira.parqueos.usuario.dto.RolDtos.RolResponse;
import com.akira.parqueos.usuario.repository.PermisoRepository;
import com.akira.parqueos.usuario.repository.RolRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los roles son definiciones globales compartidas por todos los parqueaderos,
 * por eso modificarlos requiere el permiso ROL_GESTIONAR con alcance global.
 */
@Service
@RequiredArgsConstructor
public class RolService {

    private final RolRepository rolRepository;
    private final PermisoRepository permisoRepository;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public List<RolResponse> listar() {
        return rolRepository.findAllByOrderByNombreAsc().stream().map(RolResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public RolResponse obtener(Long id) {
        return RolResponse.de(buscar(id));
    }

    @Transactional(readOnly = true)
    public List<PermisoResponse> permisos() {
        return permisoRepository.findAllByOrderByModuloAscCodigoAsc().stream().map(PermisoResponse::de).toList();
    }

    @Transactional
    public RolResponse crear(RolRequest req) {
        contexto.requierePermisoGlobal(Permisos.ROL_GESTIONAR);
        if (rolRepository.existsByCodigo(req.codigo())) {
            throw new ConflictoException("Ya existe el rol " + req.codigo());
        }
        Rol r = new Rol();
        r.setCodigo(req.codigo());
        r.setNombre(req.nombre().trim());
        r.setDescripcion(req.descripcion());
        r.setAlcance(req.alcance());
        r.setPermisos(resolverPermisos(req.permisos()));
        rolRepository.save(r);
        RolResponse respuesta = RolResponse.de(r);
        auditoria.registrar(OperacionAuditoria.CREAR, "roles", r.getId(), null, null, respuesta);
        return respuesta;
    }

    @Transactional
    public RolResponse actualizar(Long id, RolRequest req) {
        contexto.requierePermisoGlobal(Permisos.ROL_GESTIONAR);
        Rol r = buscar(id);
        if (Rol.SUPER_ADMIN.equals(r.getCodigo())) {
            throw new ReglaNegocioException("ROL_PROTEGIDO", "El rol SUPER_ADMIN no se puede modificar");
        }
        if (r.isSistema() && (!r.getCodigo().equals(req.codigo()) || r.getAlcance() != req.alcance())) {
            throw new ReglaNegocioException("ROL_SISTEMA", "No se puede cambiar el código ni el alcance de un rol del sistema");
        }
        if (!r.getCodigo().equals(req.codigo()) && rolRepository.existsByCodigo(req.codigo())) {
            throw new ConflictoException("Ya existe el rol " + req.codigo());
        }
        RolResponse antes = RolResponse.de(r);
        r.setCodigo(req.codigo());
        r.setNombre(req.nombre().trim());
        r.setDescripcion(req.descripcion());
        r.setAlcance(req.alcance());
        r.setPermisos(resolverPermisos(req.permisos()));
        rolRepository.flush();
        RolResponse despues = RolResponse.de(r);
        auditoria.registrar(OperacionAuditoria.CAMBIO_PERMISOS, "roles", id, null, antes, despues);
        return despues;
    }

    @Transactional
    public RolResponse cambiarEstado(Long id, boolean activo) {
        contexto.requierePermisoGlobal(Permisos.ROL_GESTIONAR);
        Rol r = buscar(id);
        if (r.isSistema()) {
            throw new ReglaNegocioException("ROL_SISTEMA", "Los roles del sistema no se pueden desactivar");
        }
        r.setActivo(activo);
        auditoria.registrar(activo ? OperacionAuditoria.ACTIVAR : OperacionAuditoria.DESACTIVAR, "roles", id, null,
                null, null);
        return RolResponse.de(r);
    }

    private Rol buscar(Long id) {
        return rolRepository.findWithPermisosById(id).orElseThrow(() -> new RecursoNoEncontradoException("Rol", id));
    }

    private Set<Permiso> resolverPermisos(Set<String> codigos) {
        Map<String, Permiso> todos = permisoRepository.findAll().stream()
                .collect(Collectors.toMap(Permiso::getCodigo, Function.identity()));
        Set<String> invalidos = codigos.stream().filter(c -> !todos.containsKey(c)).collect(Collectors.toSet());
        if (!invalidos.isEmpty()) {
            throw new ReglaNegocioException("PERMISO_INVALIDO", "Permisos inexistentes: " + invalidos);
        }
        return codigos.stream().map(todos::get).collect(Collectors.toCollection(HashSet::new));
    }
}
