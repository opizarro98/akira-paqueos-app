package com.akira.parqueos.pago.web;

import com.akira.parqueos.pago.dto.DescuentoDtos.DescuentoRequest;
import com.akira.parqueos.pago.dto.DescuentoDtos.DescuentoResponse;
import com.akira.parqueos.pago.service.DescuentoService;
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
@RequestMapping("/api/descuentos")
@RequiredArgsConstructor
@Tag(name = "Descuentos")
public class DescuentoController {

    private final DescuentoService service;

    @GetMapping
    public List<DescuentoResponse> listar(@RequestParam(required = false) Long parqueaderoId) {
        return service.listar(parqueaderoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('DESCUENTO_GESTIONAR')")
    public DescuentoResponse crear(@Valid @RequestBody DescuentoRequest req) {
        return service.crear(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('DESCUENTO_GESTIONAR')")
    public DescuentoResponse actualizar(@PathVariable Long id, @Valid @RequestBody DescuentoRequest req) {
        return service.actualizar(id, req);
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAuthority('DESCUENTO_GESTIONAR')")
    public DescuentoResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }
}
