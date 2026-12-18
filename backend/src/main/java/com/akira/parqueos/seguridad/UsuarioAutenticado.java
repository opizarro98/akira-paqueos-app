package com.akira.parqueos.seguridad;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Usuario autenticado en la petición actual.
 *
 * @param permisosGlobales       permisos de roles con alcance GLOBAL (aplican a todo el sistema)
 * @param permisosPorParqueadero permisos de roles asignados a cada parqueadero
 * @param rolesPorParqueadero    códigos de rol por parqueadero
 * @param parqueaderoActual      parqueadero seleccionado (encabezado X-Parqueadero-Id) o nulo
 */
public record UsuarioAutenticado(
        Long id,
        String username,
        String nombreCompleto,
        Long sesionId,
        Set<String> rolesGlobales,
        Set<String> permisosGlobales,
        Map<Long, Set<String>> permisosPorParqueadero,
        Map<Long, Set<String>> rolesPorParqueadero,
        Long parqueaderoActual) {

    public boolean esSuperAdmin() {
        return rolesGlobales.contains("SUPER_ADMIN");
    }

    /** Acceso global: puede operar sobre cualquier parqueadero. */
    public boolean tieneAccesoGlobal() {
        return !rolesGlobales.isEmpty();
    }

    public boolean tieneAcceso(Long parqueaderoId) {
        return tieneAccesoGlobal() || permisosPorParqueadero.containsKey(parqueaderoId);
    }

    public boolean tienePermisoGlobal(String permiso) {
        return permisosGlobales.contains(permiso);
    }

    public boolean tienePermisoEn(Long parqueaderoId, String permiso) {
        return permisosGlobales.contains(permiso)
                || permisosPorParqueadero.getOrDefault(parqueaderoId, Set.of()).contains(permiso);
    }

    /** Parqueaderos donde tiene el permiso indicado (sin contar el acceso global). */
    public Set<Long> parqueaderosConPermiso(String permiso) {
        return permisosPorParqueadero.entrySet().stream()
                .filter(e -> e.getValue().contains(permiso))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    public UsuarioAutenticado conParqueaderoActual(Long parqueaderoId) {
        return new UsuarioAutenticado(id, username, nombreCompleto, sesionId, rolesGlobales, permisosGlobales,
                permisosPorParqueadero, rolesPorParqueadero, parqueaderoId);
    }

    /**
     * Autoridades de Spring Security. Con parqueadero seleccionado: permisos globales + los de ese parqueadero.
     * Sin parqueadero: permisos globales + la unión de todos (los servicios filtran los datos por acceso).
     */
    public Collection<GrantedAuthority> authorities() {
        Set<String> permisos = new HashSet<>(permisosGlobales);
        Set<String> roles = new HashSet<>(rolesGlobales);
        if (parqueaderoActual != null) {
            permisos.addAll(permisosPorParqueadero.getOrDefault(parqueaderoActual, Set.of()));
            roles.addAll(rolesPorParqueadero.getOrDefault(parqueaderoActual, Set.of()));
        } else {
            permisosPorParqueadero.values().forEach(permisos::addAll);
            rolesPorParqueadero.values().forEach(roles::addAll);
        }
        Set<GrantedAuthority> authorities = new HashSet<>();
        permisos.forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
        roles.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r)));
        return authorities;
    }
}
