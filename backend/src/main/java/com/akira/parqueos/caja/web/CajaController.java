package com.akira.parqueos.caja.web;

import com.akira.parqueos.caja.domain.EstadoCaja;
import com.akira.parqueos.caja.dto.CajaDtos.AperturaRequest;
import com.akira.parqueos.caja.dto.CajaDtos.CajaDetalleResponse;
import com.akira.parqueos.caja.dto.CajaDtos.CajaHistorialResponse;
import com.akira.parqueos.caja.dto.CajaDtos.CierreRequest;
import com.akira.parqueos.caja.dto.CajaDtos.MovimientoRequest;
import com.akira.parqueos.caja.dto.CajaDtos.MovimientoResponse;
import com.akira.parqueos.caja.dto.CajaDtos.ReversoRequest;
import com.akira.parqueos.caja.service.CajaService;
import com.akira.parqueos.common.web.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sesiones de caja del parqueadero seleccionado (encabezado X-Parqueadero-Id). */
@RestController
@RequestMapping("/api/cajas")
@RequiredArgsConstructor
@Tag(name = "Cajas", description = "Apertura, movimientos, arqueo, cierre e historial de cajas")
public class CajaController {

    private final CajaService service;

    @PostMapping("/apertura")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CAJA_OPERAR')")
    @Operation(summary = "Abre una sesión de caja para el usuario actual con el monto inicial")
    public CajaDetalleResponse abrir(@Valid @RequestBody AperturaRequest req) {
        return service.abrir(req);
    }

    @GetMapping("/actual")
    @Operation(summary = "Caja abierta del usuario actual con sus totales (204 si no tiene una)")
    public ResponseEntity<CajaDetalleResponse> actual() {
        return service.actual().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('CAJA_OPERAR', 'CAJA_SUPERVISAR')")
    @Operation(summary = "Historial de cajas (un cajero solo ve las suyas)")
    public PaginaResponse<CajaHistorialResponse> listar(
            @RequestParam(required = false) EstadoCaja estado,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @PageableDefault(size = 20) Pageable pageable) {
        return service.listar(estado, usuarioId, desde, hasta, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('CAJA_OPERAR', 'CAJA_SUPERVISAR')")
    @Operation(summary = "Detalle de una caja: totales, cierre y datos para el reporte")
    public CajaDetalleResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/movimientos")
    @PreAuthorize("hasAnyAuthority('CAJA_OPERAR', 'CAJA_SUPERVISAR')")
    @Operation(summary = "Movimientos de una caja (por defecto, la caja abierta del usuario)")
    public List<MovimientoResponse> movimientos(@RequestParam(required = false) Long cajaId) {
        return service.movimientos(cajaId);
    }

    @PostMapping("/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CAJA_OPERAR')")
    @Operation(summary = "Registra un egreso, retiro, gasto, ingreso manual o ajuste en la caja propia")
    public MovimientoResponse registrarMovimiento(@Valid @RequestBody MovimientoRequest req) {
        return service.registrarMovimiento(req);
    }

    @PostMapping("/movimientos/{id}/reverso")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyAuthority('CAJA_OPERAR', 'CAJA_SUPERVISAR')")
    @Operation(summary = "Revierte un movimiento manual (requiere autorización)")
    public MovimientoResponse revertir(@PathVariable Long id, @Valid @RequestBody ReversoRequest req) {
        return service.revertir(id, req);
    }

    @PostMapping("/cierre")
    @PreAuthorize("hasAnyAuthority('CAJA_OPERAR', 'CAJA_SUPERVISAR')")
    @Operation(summary = "Registra el arqueo y cierra la caja (la propia, o la de otro cajero si supervisa)")
    public CajaDetalleResponse cerrar(@Valid @RequestBody CierreRequest req) {
        return service.cerrar(req);
    }
}
