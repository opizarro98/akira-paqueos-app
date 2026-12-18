package com.akira.parqueos.usuario.dto;

import com.akira.parqueos.usuario.domain.AlcanceRol;
import com.akira.parqueos.usuario.domain.Permiso;
import com.akira.parqueos.usuario.domain.Rol;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public final class RolDtos {

    private RolDtos() {
    }

    public record RolRequest(
            @NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{2,39}$", message = "Código: mayúsculas, números y _")
            String codigo,
            @NotBlank @Size(max = 100) String nombre,
            @Size(max = 300) String descripcion,
            @NotNull AlcanceRol alcance,
            @NotNull Set<String> permisos) {
    }

    public record PermisoResponse(Long id, String codigo, String nombre, String modulo, String descripcion) {

        public static PermisoResponse de(Permiso p) {
            return new PermisoResponse(p.getId(), p.getCodigo(), p.getNombre(), p.getModulo(), p.getDescripcion());
        }
    }

    public record RolResponse(Long id, String codigo, String nombre, String descripcion, AlcanceRol alcance,
                              boolean sistema, boolean activo, List<String> permisos) {

        public static RolResponse de(Rol r) {
            return new RolResponse(r.getId(), r.getCodigo(), r.getNombre(), r.getDescripcion(), r.getAlcance(),
                    r.isSistema(), r.isActivo(),
                    r.getPermisos().stream().map(Permiso::getCodigo).sorted(Comparator.naturalOrder()).toList());
        }
    }
}
