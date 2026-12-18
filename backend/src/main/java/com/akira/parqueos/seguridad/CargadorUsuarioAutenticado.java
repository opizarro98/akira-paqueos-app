package com.akira.parqueos.seguridad;

import com.akira.parqueos.usuario.domain.AlcanceRol;
import com.akira.parqueos.usuario.domain.Permiso;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.domain.UsuarioRol;
import com.akira.parqueos.usuario.repository.UsuarioRolRepository;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Construye el {@link UsuarioAutenticado} a partir de las asignaciones de roles vigentes. */
@Component
@RequiredArgsConstructor
public class CargadorUsuarioAutenticado {

    private final UsuarioRolRepository usuarioRolRepository;

    @Transactional(readOnly = true)
    public UsuarioAutenticado cargar(Usuario usuario, Long sesionId) {
        List<UsuarioRol> asignaciones = usuarioRolRepository.findActivasConPermisos(usuario.getId());

        Set<String> rolesGlobales = new HashSet<>();
        Set<String> permisosGlobales = new HashSet<>();
        Map<Long, Set<String>> permisosPorParqueadero = new HashMap<>();
        Map<Long, Set<String>> rolesPorParqueadero = new HashMap<>();

        for (UsuarioRol ur : asignaciones) {
            Set<String> permisos = ur.getRol().getPermisos().stream()
                    .map(Permiso::getCodigo)
                    .collect(java.util.stream.Collectors.toSet());
            if (ur.getRol().getAlcance() == AlcanceRol.GLOBAL || ur.getParqueadero() == null) {
                rolesGlobales.add(ur.getRol().getCodigo());
                permisosGlobales.addAll(permisos);
            } else if (ur.getParqueadero().isActivo()) {
                Long pid = ur.getParqueadero().getId();
                permisosPorParqueadero.computeIfAbsent(pid, k -> new HashSet<>()).addAll(permisos);
                rolesPorParqueadero.computeIfAbsent(pid, k -> new HashSet<>()).add(ur.getRol().getCodigo());
            }
        }
        return new UsuarioAutenticado(usuario.getId(), usuario.getUsername(), usuario.nombreCompleto(), sesionId,
                Set.copyOf(rolesGlobales), Set.copyOf(permisosGlobales),
                Map.copyOf(permisosPorParqueadero), Map.copyOf(rolesPorParqueadero), null);
    }
}
