package com.akira.parqueos.catalogo.web;

import com.akira.parqueos.catalogo.dto.CatalogoDtos.MetodoPagoRequest;
import com.akira.parqueos.catalogo.dto.CatalogoDtos.MetodoPagoResponse;
import com.akira.parqueos.catalogo.dto.CatalogoDtos.TipoVehiculoRequest;
import com.akira.parqueos.catalogo.dto.CatalogoDtos.TipoVehiculoResponse;
import com.akira.parqueos.catalogo.service.CatalogoService;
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
@RequestMapping("/api/catalogos")
@RequiredArgsConstructor
@Tag(name = "Catálogos", description = "Tipos de vehículo y métodos de pago")
public class CatalogoController {

    private final CatalogoService service;

    @GetMapping("/tipos-vehiculo")
    public List<TipoVehiculoResponse> tiposVehiculo(@RequestParam(defaultValue = "true") boolean soloActivos) {
        return service.tiposVehiculo(soloActivos);
    }

    @PostMapping("/tipos-vehiculo")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    public TipoVehiculoResponse crearTipo(@Valid @RequestBody TipoVehiculoRequest req) {
        return service.crearTipo(req);
    }

    @PutMapping("/tipos-vehiculo/{id}")
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    public TipoVehiculoResponse actualizarTipo(@PathVariable Long id, @Valid @RequestBody TipoVehiculoRequest req) {
        return service.actualizarTipo(id, req);
    }

    @PatchMapping("/tipos-vehiculo/{id}/estado")
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    public TipoVehiculoResponse estadoTipo(@PathVariable Long id, @RequestParam boolean activo) {
        return service.estadoTipo(id, activo);
    }

    @GetMapping("/metodos-pago")
    public List<MetodoPagoResponse> metodosPago(@RequestParam(defaultValue = "true") boolean soloActivos) {
        return service.metodosPago(soloActivos);
    }

    @PostMapping("/metodos-pago")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    public MetodoPagoResponse crearMetodo(@Valid @RequestBody MetodoPagoRequest req) {
        return service.crearMetodo(req);
    }

    @PutMapping("/metodos-pago/{id}")
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    public MetodoPagoResponse actualizarMetodo(@PathVariable Long id, @Valid @RequestBody MetodoPagoRequest req) {
        return service.actualizarMetodo(id, req);
    }

    @PatchMapping("/metodos-pago/{id}/estado")
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    public MetodoPagoResponse estadoMetodo(@PathVariable Long id, @RequestParam boolean activo) {
        return service.estadoMetodo(id, activo);
    }
}
