package com.akira.parqueos.parqueadero.web;

import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ConfiguracionParqueaderoRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ConfiguracionParqueaderoResponse;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.EspacioRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.EspacioResponse;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.EstadoEspacioRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.GenerarEspaciosRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ParqueaderoRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ParqueaderoResponse;
import com.akira.parqueos.parqueadero.service.EspacioService;
import com.akira.parqueos.parqueadero.service.ParqueaderoService;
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
@RequestMapping("/api/parqueaderos")
@RequiredArgsConstructor
@Tag(name = "Parqueaderos", description = "Parqueaderos, su configuración y espacios")
public class ParqueaderoController {

    private final ParqueaderoService service;
    private final EspacioService espacioService;

    @GetMapping
    @Operation(summary = "Parqueaderos a los que el usuario tiene acceso")
    public List<ParqueaderoResponse> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public ParqueaderoResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PARQUEADERO_GESTIONAR')")
    @Operation(summary = "Crear parqueadero (requiere permiso global)")
    public ParqueaderoResponse crear(@Valid @RequestBody ParqueaderoRequest req) {
        return service.crear(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('PARQUEADERO_GESTIONAR')")
    public ParqueaderoResponse actualizar(@PathVariable Long id, @Valid @RequestBody ParqueaderoRequest req) {
        return service.actualizar(id, req);
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAuthority('PARQUEADERO_GESTIONAR')")
    public ParqueaderoResponse cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return service.cambiarEstado(id, activo);
    }

    @GetMapping("/{id}/configuracion")
    @Operation(summary = "Configuración de horarios, tolerancias e impresión")
    public ConfiguracionParqueaderoResponse configuracion(@PathVariable Long id) {
        return service.obtenerConfiguracion(id);
    }

    @PutMapping("/{id}/configuracion")
    @PreAuthorize("hasAuthority('PARQUEADERO_GESTIONAR')")
    public ConfiguracionParqueaderoResponse actualizarConfiguracion(
            @PathVariable Long id, @Valid @RequestBody ConfiguracionParqueaderoRequest req) {
        return service.actualizarConfiguracion(id, req);
    }

    @GetMapping("/{id}/espacios")
    public List<EspacioResponse> espacios(@PathVariable Long id) {
        return espacioService.listar(id);
    }

    @PostMapping("/{id}/espacios")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ESPACIO_GESTIONAR')")
    public EspacioResponse crearEspacio(@PathVariable Long id, @Valid @RequestBody EspacioRequest req) {
        return espacioService.crear(id, req);
    }

    @PostMapping("/{id}/espacios/generar")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ESPACIO_GESTIONAR')")
    @Operation(summary = "Generar espacios consecutivos (ej. A-001 ... A-050)")
    public List<EspacioResponse> generarEspacios(@PathVariable Long id,
                                                 @Valid @RequestBody GenerarEspaciosRequest req) {
        return espacioService.generar(id, req);
    }

    @PutMapping("/{id}/espacios/{espacioId}")
    @PreAuthorize("hasAuthority('ESPACIO_GESTIONAR')")
    public EspacioResponse actualizarEspacio(@PathVariable Long id, @PathVariable Long espacioId,
                                             @Valid @RequestBody EspacioRequest req) {
        return espacioService.actualizar(id, espacioId, req);
    }

    @PatchMapping("/{id}/espacios/{espacioId}/estado")
    @PreAuthorize("hasAuthority('ESPACIO_GESTIONAR')")
    public EspacioResponse cambiarEstadoEspacio(@PathVariable Long id, @PathVariable Long espacioId,
                                                @Valid @RequestBody EstadoEspacioRequest req) {
        return espacioService.cambiarEstado(id, espacioId, req.estado());
    }
}
