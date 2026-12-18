package com.akira.parqueos.usuario.web;

import com.akira.parqueos.usuario.dto.RolDtos.PermisoResponse;
import com.akira.parqueos.usuario.dto.RolDtos.RolRequest;
import com.akira.parqueos.usuario.dto.RolDtos.RolResponse;
import com.akira.parqueos.usuario.service.RolService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Roles y permisos")
public class RolController {

    private final RolService service;

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('USUARIO_VER', 'ROL_GESTIONAR')")
    public List<RolResponse> listar() {
        return service.listar();
    }

    @GetMapping("/roles/{id}")
    @PreAuthorize("hasAnyAuthority('USUARIO_VER', 'ROL_GESTIONAR')")
    public RolResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ROL_GESTIONAR')")
    public RolResponse crear(@Valid @RequestBody RolRequest req) {
        return service.crear(req);
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROL_GESTIONAR')")
    public RolResponse actualizar(@PathVariable Long id, @Valid @RequestBody RolRequest req) {
        return service.actualizar(id, req);
    }

    @PatchMapping("/roles/{id}/estado")
    @PreAuthorize("hasAuthority('ROL_GESTIONAR')")
    public RolResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }

    @GetMapping("/permisos")
    @PreAuthorize("hasAnyAuthority('USUARIO_VER', 'ROL_GESTIONAR')")
    public List<PermisoResponse> permisos() {
        return service.permisos();
    }
}
