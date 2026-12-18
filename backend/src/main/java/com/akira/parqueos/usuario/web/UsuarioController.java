package com.akira.parqueos.usuario.web;

import com.akira.parqueos.auth.dto.AuthDtos.SesionResponse;
import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.usuario.dto.UsuarioDtos.ActualizarUsuarioRequest;
import com.akira.parqueos.usuario.dto.UsuarioDtos.AsignarRolesRequest;
import com.akira.parqueos.usuario.dto.UsuarioDtos.CrearUsuarioRequest;
import com.akira.parqueos.usuario.dto.UsuarioDtos.RestablecerPasswordAdminRequest;
import com.akira.parqueos.usuario.dto.UsuarioDtos.UsuarioResponse;
import com.akira.parqueos.usuario.dto.UsuarioDtos.UsuarioResumenResponse;
import com.akira.parqueos.usuario.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Tag(name = "Usuarios", description = "Usuarios, asignación de roles y sesiones")
public class UsuarioController {

    private final UsuarioService service;

    @GetMapping
    @PreAuthorize("hasAuthority('USUARIO_VER')")
    @Operation(summary = "Buscar usuarios (paginado)")
    public PaginaResponse<UsuarioResumenResponse> listar(
            @RequestParam(required = false) String q,
            @PageableDefault(size = 20, sort = "username", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.listar(q, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USUARIO_VER')")
    public UsuarioResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public UsuarioResponse crear(@Valid @RequestBody CrearUsuarioRequest req) {
        return service.crear(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public UsuarioResponse actualizar(@PathVariable Long id, @Valid @RequestBody ActualizarUsuarioRequest req) {
        return service.actualizar(id, req);
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public UsuarioResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }

    @PostMapping("/{id}/desbloquear")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public UsuarioResponse desbloquear(@PathVariable Long id) {
        return service.desbloquear(id);
    }

    @PostMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    @Operation(summary = "Asignar contraseña temporal (se exigirá cambiarla)")
    public void restablecerPassword(@PathVariable Long id, @Valid @RequestBody RestablecerPasswordAdminRequest req) {
        service.restablecerPassword(id, req.nuevaPassword());
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    @Operation(summary = "Reemplazar las asignaciones de rol (dentro del alcance del usuario actual)")
    public UsuarioResponse asignarRoles(@PathVariable Long id, @Valid @RequestBody AsignarRolesRequest req) {
        return service.asignarRoles(id, req.roles());
    }

    @GetMapping("/{id}/sesiones")
    @PreAuthorize("hasAuthority('SESION_GESTIONAR')")
    public List<SesionResponse> sesiones(@PathVariable Long id) {
        return service.sesiones(id);
    }

    @DeleteMapping("/{id}/sesiones")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('SESION_GESTIONAR')")
    @Operation(summary = "Cerrar todas las sesiones del usuario")
    public void revocarSesiones(@PathVariable Long id) {
        service.revocarSesiones(id);
    }

    @DeleteMapping("/{id}/sesiones/{sesionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('SESION_GESTIONAR')")
    public void revocarSesion(@PathVariable Long id, @PathVariable Long sesionId) {
        service.revocarSesion(id, sesionId);
    }
}
