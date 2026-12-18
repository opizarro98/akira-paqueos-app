package com.akira.parqueos.caja.dto;

import com.akira.parqueos.caja.domain.Caja;
import com.akira.parqueos.caja.domain.CajaMovimiento;
import com.akira.parqueos.caja.domain.EstadoCaja;
import com.akira.parqueos.caja.domain.Naturaleza;
import com.akira.parqueos.caja.domain.TipoMovimiento;
import com.akira.parqueos.catalogo.domain.CategoriaMetodoPago;
import com.akira.parqueos.seguridad.Autorizacion;
import com.akira.parqueos.ticket.dto.TicketDtos.EncabezadoImpresion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public final class CajaDtos {

    private CajaDtos() {
    }

    // ------------------------------------------------------------------ solicitudes

    public record AperturaRequest(
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal montoInicial,
            @Size(max = 500) String observaciones) {
    }

    /**
     * Movimiento manual de la caja propia. EGRESO, RETIRO y GASTO_OPERATIVO restan efectivo;
     * INGRESO_MANUAL suma; AJUSTE indica la naturaleza. INGRESO_MANUAL y AJUSTE requieren autorización.
     */
    public record MovimientoRequest(
            @NotNull TipoMovimiento tipo,
            Naturaleza naturaleza,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal monto,
            @NotBlank @Size(max = 300) String concepto,
            @Size(max = 100) String referencia,
            @Valid Autorizacion autorizacion) {
    }

    public record ReversoRequest(@NotBlank @Size(min = 5, max = 300) String motivo, @Valid Autorizacion autorizacion) {
    }

    /**
     * Arqueo y cierre. {@code cajaId} vacío cierra la caja abierta del usuario; con valor, un
     * supervisor puede cerrar la caja de otro cajero. {@code detalleArqueo}: denominación -> cantidad.
     */
    public record CierreRequest(
            Long cajaId,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal saldoDeclarado,
            Map<String, Integer> detalleArqueo,
            @Size(max = 500) String observaciones,
            @Valid Autorizacion autorizacion) {
    }

    // ------------------------------------------------------------------ respuestas

    public record CajaResponse(Long id, Long parqueaderoId, String numero, Long usuarioId, String usuario,
                               String usuarioNombre, EstadoCaja estado, Instant fechaApertura, BigDecimal montoInicial,
                               String observacionesApertura, Instant fechaCierre) {

        public static CajaResponse de(Caja c) {
            return new CajaResponse(c.getId(), c.getParqueadero().getId(), c.getNumero(), c.getUsuario().getId(),
                    c.getUsuario().getUsername(), c.getUsuario().nombreCompleto(), c.getEstado(),
                    c.getFechaApertura(), c.getMontoInicial(), c.getObservacionesApertura(), c.getFechaCierre());
        }
    }

    /** Fila del historial de cajas (incluye los datos del cierre si la caja está cerrada). */
    public record CajaHistorialResponse(Long id, String numero, String usuario, String usuarioNombre, EstadoCaja estado,
                                        Instant fechaApertura, Instant fechaCierre, BigDecimal montoInicial,
                                        BigDecimal saldoEsperado, BigDecimal saldoDeclarado, BigDecimal diferencia,
                                        Integer cantidadTickets) {
    }

    /** Totales calculados a partir de los movimientos. Los egresos se informan en positivo. */
    public record ResumenCaja(BigDecimal saldoInicial, BigDecimal totalEfectivo, BigDecimal totalTarjeta,
                              BigDecimal totalTransferencia, BigDecimal totalOtros, BigDecimal totalCobrado,
                              BigDecimal totalIngresosManuales, BigDecimal totalEgresos, BigDecimal totalGastos,
                              BigDecimal totalRetiros, BigDecimal totalAjustes, BigDecimal saldoEsperado,
                              long cantidadPagos, int cantidadMovimientos) {
    }

    public record MovimientoResponse(Long id, TipoMovimiento tipo, Naturaleza naturaleza, String metodoPago,
                                     CategoriaMetodoPago categoria, BigDecimal monto, Long pagoId,
                                     String numeroComprobante, String concepto, String referencia,
                                     Long movimientoRevertidoId, boolean revertido, String usuario,
                                     String autorizadoPor, Instant fecha) {

        public static MovimientoResponse de(CajaMovimiento m, boolean revertido) {
            return new MovimientoResponse(m.getId(), m.getTipo(), m.getNaturaleza(), m.getMetodoPago().getNombre(),
                    m.getMetodoPago().getCategoria(), m.getMonto(), m.getPago() == null ? null : m.getPago().getId(),
                    m.getPago() == null ? null : m.getPago().getNumeroComprobante(), m.getConcepto(),
                    m.getReferencia(), m.getMovimientoRevertido() == null ? null : m.getMovimientoRevertido().getId(),
                    revertido, m.getUsuario().getUsername(),
                    m.getAutorizadoPor() == null ? null : m.getAutorizadoPor().getUsername(), m.getFecha());
        }
    }

    public record CierreResponse(Long id, BigDecimal saldoInicial, BigDecimal totalEfectivo, BigDecimal totalTarjeta,
                                 BigDecimal totalTransferencia, BigDecimal totalOtros,
                                 BigDecimal totalIngresosManuales, BigDecimal totalEgresos, BigDecimal totalRetiros,
                                 BigDecimal totalAjustes, BigDecimal saldoEsperado, BigDecimal saldoDeclarado,
                                 BigDecimal diferencia, Map<String, Integer> detalleArqueo, int cantidadTickets,
                                 String observaciones, String usuario, String supervisadoPor, Instant fechaCierre) {
    }

    /** Caja con sus totales, su cierre (si existe) y los datos para imprimir el reporte. */
    public record CajaDetalleResponse(CajaResponse caja, ResumenCaja resumen, CierreResponse cierre,
                                      BigDecimal diferenciaTolerada, EncabezadoImpresion encabezado) {
    }
}
