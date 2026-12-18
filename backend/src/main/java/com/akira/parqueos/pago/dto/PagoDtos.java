package com.akira.parqueos.pago.dto;

import com.akira.parqueos.catalogo.domain.CategoriaMetodoPago;
import com.akira.parqueos.pago.domain.EstadoPago;
import com.akira.parqueos.pago.domain.Pago;
import com.akira.parqueos.pago.domain.PagoDetalle;
import com.akira.parqueos.seguridad.Autorizacion;
import com.akira.parqueos.ticket.dto.TicketDtos.EncabezadoImpresion;
import com.akira.parqueos.ticket.dto.TicketDtos.TicketResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class PagoDtos {

    private PagoDtos() {
    }

    /**
     * Forma de pago. En efectivo, {@code montoRecibido} es lo que entrega el cliente y el vuelto
     * se calcula en el servidor; en pagos electrónicos se registra la referencia.
     */
    public record DetallePagoRequest(
            @NotNull Long metodoPagoId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal monto,
            @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal montoRecibido,
            @Size(max = 100) String referencia) {
    }

    /**
     * Cobro de un ticket. El total lo calcula el servidor: la suma de los detalles debe coincidir.
     * {@code idempotencyKey} identifica el intento de cobro; si se reenvía, se devuelve el mismo pago.
     */
    public record PagoRequest(
            @NotNull Long ticketId,
            Long descuentoId,
            @NotNull @Size(max = 5) List<@Valid DetallePagoRequest> detalles,
            @NotBlank @Size(min = 8, max = 64) String idempotencyKey,
            @Valid Autorizacion autorizacion,
            @Size(max = 500) String observaciones) {
    }

    public record AnulacionPagoRequest(@NotBlank @Size(min = 5, max = 300) String motivo,
                                       @Valid Autorizacion autorizacion) {
    }

    public record DetallePagoResponse(Long metodoPagoId, String metodoPago, CategoriaMetodoPago categoria,
                                      BigDecimal monto, BigDecimal montoRecibido, BigDecimal vuelto,
                                      String referencia) {

        public static DetallePagoResponse de(PagoDetalle d) {
            return new DetallePagoResponse(d.getMetodoPago().getId(), d.getMetodoPago().getNombre(),
                    d.getMetodoPago().getCategoria(), d.getMonto(), d.getMontoRecibido(), d.getVuelto(),
                    d.getReferencia());
        }
    }

    public record PagoResponse(Long id, String numeroComprobante, Long ticketId, String ticketNumero, String placa,
                               Long cajaId, String cajaNumero, BigDecimal subtotal, String descuentoCodigo,
                               String descuentoNombre, BigDecimal valorDescuento, String descuentoAutorizadoPor,
                               BigDecimal total, BigDecimal totalRecibido, BigDecimal vuelto, EstadoPago estado,
                               Instant fechaPago, String usuario, String anuladoPor, Instant anuladoEn,
                               String motivoAnulacion, List<DetallePagoResponse> detalles) {

        public static PagoResponse de(Pago p) {
            List<DetallePagoResponse> detalles = p.getDetalles().stream().map(DetallePagoResponse::de).toList();
            BigDecimal recibido = detalles.stream()
                    .map(d -> d.montoRecibido() != null ? d.montoRecibido() : d.monto())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal vuelto = detalles.stream().map(DetallePagoResponse::vuelto)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new PagoResponse(p.getId(), p.getNumeroComprobante(), p.getTicket().getId(),
                    p.getTicket().getNumero(), p.getTicket().getPlaca(), p.getCaja().getId(), p.getCaja().getNumero(),
                    p.getSubtotal(), p.getDescuento() == null ? null : p.getDescuento().getCodigo(),
                    p.getDescuento() == null ? null : p.getDescuento().getNombre(), p.getValorDescuento(),
                    p.getDescuentoAutorizadoPor() == null ? null : p.getDescuentoAutorizadoPor().getUsername(),
                    p.getTotal(), recibido, vuelto, p.getEstado(), p.getFechaPago(), p.getUsuario().getUsername(),
                    p.getAnuladoPor() == null ? null : p.getAnuladoPor().getUsername(), p.getAnuladoEn(),
                    p.getMotivoAnulacion(), detalles);
        }
    }

    /** Fila del listado de pagos (sin el detalle de formas de pago). */
    public record PagoResumenResponse(Long id, String numeroComprobante, Long ticketId, String ticketNumero,
                                      String placa, String cajaNumero, BigDecimal subtotal, BigDecimal valorDescuento,
                                      BigDecimal total, EstadoPago estado, Instant fechaPago, String usuario) {

        public static PagoResumenResponse de(Pago p) {
            return new PagoResumenResponse(p.getId(), p.getNumeroComprobante(), p.getTicket().getId(),
                    p.getTicket().getNumero(), p.getTicket().getPlaca(), p.getCaja().getNumero(), p.getSubtotal(),
                    p.getValorDescuento(), p.getTotal(), p.getEstado(), p.getFechaPago(), p.getUsuario().getUsername());
        }
    }

    /** Datos para imprimir el comprobante de pago. */
    public record ComprobanteResponse(PagoResponse pago, TicketResponse ticket, EncabezadoImpresion encabezado) {
    }
}
