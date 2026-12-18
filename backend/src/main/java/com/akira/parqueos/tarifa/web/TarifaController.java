package com.akira.parqueos.tarifa.web;

import com.akira.parqueos.tarifa.dto.TarifaDtos.TarifaRequest;
import com.akira.parqueos.tarifa.dto.TarifaDtos.TarifaResponse;
import com.akira.parqueos.tarifa.dto.TarifaDtos.TarifaResumenResponse;
import com.akira.parqueos.tarifa.service.TarifaService;
import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("/api/tarifas")
@RequiredArgsConstructor
@Tag(name = "Tarifas", description = "Tarifas con vigencia y reglas configurables")
public class TarifaController {

    private final TarifaService service;

    @GetMapping
    @PreAuthorize("hasAuthority('TARIFA_VER')")
    public List<TarifaResumenResponse> listar(@RequestParam Long parqueaderoId) {
        return service.listar(parqueaderoId);
    }

    @GetMapping("/vigente")
    @PreAuthorize("hasAuthority('TARIFA_VER')")
    @Operation(summary = "Tarifa vigente ahora para un tipo de vehículo")
    public TarifaResponse vigente(@RequestParam Long parqueaderoId, @RequestParam Long tipoVehiculoId) {
        return service.vigente(parqueaderoId, tipoVehiculoId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('TARIFA_VER')")
    public TarifaResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('TARIFA_GESTIONAR')")
    @Operation(summary = "Crear tarifa (cierra automáticamente la vigencia de la anterior)")
    public TarifaResponse crear(@Valid @RequestBody TarifaRequest req) {
        return service.crear(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('TARIFA_GESTIONAR')")
    @Operation(summary = "Actualizar tarifa (si ya tiene tickets, solo nombre, descripción y fin de vigencia)")
    public TarifaResponse actualizar(@PathVariable Long id, @Valid @RequestBody TarifaRequest req) {
        return service.actualizar(id, req);
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAuthority('TARIFA_GESTIONAR')")
    public TarifaResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }
}
