package com.akira.parqueos.pago.web;

import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.pago.domain.EstadoPago;
import com.akira.parqueos.pago.dto.PagoDtos.AnulacionPagoRequest;
import com.akira.parqueos.pago.dto.PagoDtos.ComprobanteResponse;
import com.akira.parqueos.pago.dto.PagoDtos.PagoRequest;
import com.akira.parqueos.pago.dto.PagoDtos.PagoResponse;
import com.akira.parqueos.pago.dto.PagoDtos.PagoResumenResponse;
import com.akira.parqueos.pago.service.PagoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Cobros de tickets en el parqueadero seleccionado (encabezado X-Parqueadero-Id). */
@RestController
@RequestMapping("/api/pagos")
@RequiredArgsConstructor
@Tag(name = "Pagos", description = "Cobro de tickets, comprobantes y anulación de pagos")
public class PagoController {

    private final PagoService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('PAGO_REGISTRAR')")
    @Operation(summary = "Cobra un ticket en la caja abierta del usuario, finaliza el ticket y devuelve el comprobante. "
            + "Idempotente por idempotencyKey")
    public ComprobanteResponse registrar(@Valid @RequestBody PagoRequest req) {
        return service.registrar(req);
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('PAGO_REGISTRAR', 'CAJA_SUPERVISAR', 'PAGO_ANULAR')")
    @Operation(summary = "Lista pagos por caja, ticket o estado")
    public PaginaResponse<PagoResumenResponse> listar(@RequestParam(required = false) Long cajaId,
                                                      @RequestParam(required = false) Long ticketId,
                                                      @RequestParam(required = false) EstadoPago estado,
                                                      @PageableDefault(size = 20) Pageable pageable) {
        return service.listar(cajaId, ticketId, estado, pageable);
    }

    @GetMapping("/{id}/comprobante")
    @PreAuthorize("hasAnyAuthority('PAGO_REGISTRAR', 'CAJA_SUPERVISAR', 'PAGO_ANULAR', 'TICKET_REIMPRIMIR')")
    @Operation(summary = "Datos para imprimir o reimprimir el comprobante de pago")
    public ComprobanteResponse comprobante(@PathVariable Long id) {
        return service.comprobante(id);
    }

    @PostMapping("/{id}/anular")
    @PreAuthorize("hasAnyAuthority('PAGO_REGISTRAR', 'PAGO_ANULAR')")
    @Operation(summary = "Anula un pago de una caja abierta y revierte sus ingresos (requiere autorización)")
    public PagoResponse anular(@PathVariable Long id, @Valid @RequestBody AnulacionPagoRequest req) {
        return service.anular(id, req);
    }
}
