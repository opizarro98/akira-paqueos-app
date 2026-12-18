package com.akira.parqueos.ticket.web;

import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.ticket.domain.EstadoTicket;
import com.akira.parqueos.ticket.dto.TicketDtos.ImpresionTicketResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.IngresoRequest;
import com.akira.parqueos.ticket.dto.TicketDtos.LiquidacionResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.MotivoRequest;
import com.akira.parqueos.ticket.dto.TicketDtos.OcupacionResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.SalidaRequest;
import com.akira.parqueos.ticket.dto.TicketDtos.TicketResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.TicketResumenResponse;
import com.akira.parqueos.ticket.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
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

/** Operación de vehículos en el parqueadero seleccionado (encabezado X-Parqueadero-Id). */
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
@Tag(name = "Tickets", description = "Ingreso, vehículos estacionados, liquidación, salida y anulación")
public class TicketController {

    private final TicketService service;

    @PostMapping("/ingreso")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('TICKET_INGRESAR')")
    @Operation(summary = "Registra el ingreso de un vehículo y devuelve los datos para imprimir el ticket")
    public ImpresionTicketResponse ingresar(@Valid @RequestBody IngresoRequest req) {
        return service.ingresar(req);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('TICKET_VER')")
    @Operation(summary = "Lista tickets con filtros (estado, placa o número, rango de fecha de ingreso)")
    public PaginaResponse<TicketResumenResponse> listar(
            @RequestParam(required = false) List<EstadoTicket> estado,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @PageableDefault(size = 20) Pageable pageable) {
        return service.listar(estado, q, desde, hasta, pageable);
    }

    @GetMapping("/ocupacion")
    @Operation(summary = "Capacidad, espacios disponibles y vehículos dentro por tipo")
    public OcupacionResponse ocupacion() {
        return service.ocupacion();
    }

    @GetMapping("/buscar")
    @PreAuthorize("hasAnyAuthority('TICKET_SALIDA', 'TICKET_VER')")
    @Operation(summary = "Busca un ticket por código QR, número de ticket o placa (ticket activo)")
    public TicketResponse buscar(@RequestParam String codigo) {
        return service.buscarPorCodigo(codigo);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('TICKET_VER')")
    public TicketResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping({"/{id}/liquidacion", "/{id}/calcular-cobro"})
    @PreAuthorize("hasAuthority('TICKET_SALIDA')")
    @Operation(summary = "Calcula el valor a pagar a la hora actual del servidor (opcionalmente con un descuento)")
    public LiquidacionResponse liquidar(@PathVariable Long id, @RequestParam(required = false) Long descuentoId) {
        return service.liquidar(id, descuentoId);
    }

    @GetMapping("/{id}/impresion")
    @PreAuthorize("hasAnyAuthority('TICKET_VER', 'TICKET_REIMPRIMIR')")
    @Operation(summary = "Datos para imprimir el ticket; con reimpresion=true se audita como reimpresión")
    public ImpresionTicketResponse impresion(@PathVariable Long id,
                                             @RequestParam(defaultValue = "false") boolean reimpresion) {
        return service.impresion(id, reimpresion);
    }

    @PostMapping("/{id}/salida")
    @PreAuthorize("hasAuthority('TICKET_SALIDA')")
    @Operation(summary = "Registra la salida cuando no hay valor a pagar (p. ej. dentro de la tolerancia)")
    public TicketResponse salida(@PathVariable Long id, @Valid @RequestBody(required = false) SalidaRequest req) {
        return service.registrarSalida(id, req == null ? null : req.observaciones());
    }

    @PostMapping("/{id}/salida-autorizada")
    @PreAuthorize("hasAuthority('TICKET_SALIDA_ESPECIAL')")
    @Operation(summary = "Salida sin cobro por procedimiento especial autorizado (queda auditada)")
    public TicketResponse salidaAutorizada(@PathVariable Long id, @Valid @RequestBody MotivoRequest req) {
        return service.salidaAutorizada(id, req.motivo());
    }

    @PostMapping("/{id}/anular")
    @PreAuthorize("hasAuthority('TICKET_ANULAR')")
    @Operation(summary = "Anula un ticket activo indicando el motivo")
    public TicketResponse anular(@PathVariable Long id, @Valid @RequestBody MotivoRequest req) {
        return service.anular(id, req.motivo());
    }
}
