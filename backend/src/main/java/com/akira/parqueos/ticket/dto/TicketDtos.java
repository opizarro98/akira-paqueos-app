package com.akira.parqueos.ticket.dto;

import com.akira.parqueos.ticket.domain.EstadoTicket;
import com.akira.parqueos.ticket.domain.Ticket;
import com.akira.parqueos.tarifa.calculo.Liquidacion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TicketDtos {

    private TicketDtos() {
    }

    public record IngresoRequest(
            @NotBlank @Size(max = 15) String placa,
            @NotNull Long tipoVehiculoId,
            Long espacioId,
            @Size(max = 500) String observaciones) {
    }

    public record SalidaRequest(@Size(max = 500) String observaciones) {
    }

    public record MotivoRequest(@NotBlank @Size(min = 5, max = 300) String motivo) {
    }

    public record TicketResumenResponse(Long id, String numero, String placa, Long tipoVehiculoId,
                                        String tipoVehiculoNombre, String tipoVehiculoIcono, String tarifaNombre,
                                        String espacioCodigo, EstadoTicket estado, Instant fechaIngreso,
                                        Instant fechaSalida, Integer minutosPermanencia, BigDecimal valorTotal,
                                        String usuarioIngreso) {

        public static TicketResumenResponse de(Ticket t) {
            return new TicketResumenResponse(t.getId(), t.getNumero(), t.getPlaca(), t.getTipoVehiculo().getId(),
                    t.getTipoVehiculo().getNombre(), t.getTipoVehiculo().getIcono(), t.getTarifa().getNombre(),
                    t.getEspacio() == null ? null : t.getEspacio().getCodigo(), t.getEstado(), t.getFechaIngreso(),
                    t.getFechaSalida(), t.getMinutosPermanencia(), t.getValorTotal(),
                    t.getUsuarioIngreso().getUsername());
        }
    }

    public record TicketResponse(Long id, Long parqueaderoId, String numero, UUID codigoQr, String placa,
                                 Long tipoVehiculoId, String tipoVehiculoNombre, String tipoVehiculoIcono,
                                 Long tarifaId, String tarifaNombre, Long espacioId, String espacioCodigo,
                                 EstadoTicket estado, Instant fechaIngreso, Instant fechaSalida,
                                 Integer minutosPermanencia, BigDecimal valorCalculado, BigDecimal valorDescuento,
                                 BigDecimal valorTotal, String usuarioIngreso, String usuarioSalida,
                                 String observaciones, String anuladoPor, Instant anuladoEn, String motivoAnulacion) {

        public static TicketResponse de(Ticket t) {
            return new TicketResponse(t.getId(), t.getParqueadero().getId(), t.getNumero(), t.getCodigoQr(),
                    t.getPlaca(), t.getTipoVehiculo().getId(), t.getTipoVehiculo().getNombre(),
                    t.getTipoVehiculo().getIcono(), t.getTarifa().getId(), t.getTarifa().getNombre(),
                    t.getEspacio() == null ? null : t.getEspacio().getId(),
                    t.getEspacio() == null ? null : t.getEspacio().getCodigo(), t.getEstado(), t.getFechaIngreso(),
                    t.getFechaSalida(), t.getMinutosPermanencia(), t.getValorCalculado(), t.getValorDescuento(),
                    t.getValorTotal(), t.getUsuarioIngreso().getUsername(),
                    t.getUsuarioSalida() == null ? null : t.getUsuarioSalida().getUsername(), t.getObservaciones(),
                    t.getAnuladoPor() == null ? null : t.getAnuladoPor().getUsername(), t.getAnuladoEn(),
                    t.getMotivoAnulacion());
        }
    }

    /** Datos para imprimir el ticket de ingreso en impresoras térmicas. */
    public record ImpresionTicketResponse(TicketResponse ticket, EncabezadoImpresion encabezado,
                                          List<String> tarifa) {
    }

    public record EncabezadoImpresion(String nombre, String ruc, String direccion, String telefono, String logoUrl,
                                      String zonaHoraria, String moneda, int anchoMm, boolean mostrarLogo,
                                      boolean mostrarQr, boolean mostrarBarras, String mensaje, String pie) {
    }

    public record DescuentoAplicado(Long id, String codigo, String nombre, String tipo, BigDecimal valor,
                                    boolean requiereAutorizacion) {
    }

    /** Cálculo del valor a pagar en el momento de la consulta. */
    public record LiquidacionResponse(TicketResponse ticket, Instant fechaCalculo, long minutos, boolean enTolerancia,
                                      String tarifaNombre, List<Liquidacion.Linea> lineas, BigDecimal subtotal,
                                      DescuentoAplicado descuento, BigDecimal valorDescuento, BigDecimal total,
                                      String moneda) {
    }

    public record OcupacionTipo(Long tipoVehiculoId, String nombre, String icono, long vehiculos) {
    }

    public record OcupacionResponse(int capacidad, int disponibles, int ocupados, long ticketsActivos,
                                    List<OcupacionTipo> porTipo) {
    }
}
