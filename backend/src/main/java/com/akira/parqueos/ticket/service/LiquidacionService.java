package com.akira.parqueos.ticket.service;

import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.pago.domain.Descuento;
import com.akira.parqueos.pago.repository.DescuentoRepository;
import com.akira.parqueos.tarifa.calculo.CalculadoraTarifa;
import com.akira.parqueos.tarifa.calculo.Liquidacion;
import com.akira.parqueos.tarifa.calculo.ReglasTarifa;
import com.akira.parqueos.tarifa.domain.Tarifa;
import com.akira.parqueos.ticket.domain.Ticket;
import com.akira.parqueos.ticket.domain.TicketTarifaSnapshot;
import com.akira.parqueos.ticket.dto.TicketDtos.DescuentoAplicado;
import com.akira.parqueos.ticket.repository.TicketTarifaSnapshotRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Calcula el valor de un ticket a partir de la copia de la tarifa guardada al ingresar,
 * nunca de la tarifa actual. También aplica descuentos.
 */
@Service
@RequiredArgsConstructor
public class LiquidacionService {

    private static final TypeReference<List<ReglasTarifa.Regla>> TIPO_REGLAS = new TypeReference<>() {
    };

    private final TicketTarifaSnapshotRepository snapshotRepository;
    private final DescuentoRepository descuentoRepository;
    private final JsonMapper jsonMapper;

    /** Resultado del cálculo con el descuento aplicado. */
    public record Calculo(Liquidacion liquidacion, Descuento descuento, BigDecimal valorDescuento, BigDecimal total) {

        public DescuentoAplicado descuentoAplicado() {
            return descuento == null ? null : new DescuentoAplicado(descuento.getId(), descuento.getCodigo(),
                    descuento.getNombre(), descuento.getTipo().name(), descuento.getValor(),
                    descuento.isRequiereAutorizacion());
        }
    }

    public TicketTarifaSnapshot crearSnapshot(Ticket ticket, Tarifa tarifa) {
        TicketTarifaSnapshot s = new TicketTarifaSnapshot();
        s.setTicket(ticket);
        s.setTarifaId(tarifa.getId());
        s.setTarifaNombre(tarifa.getNombre());
        s.setTipoVehiculoCodigo(tarifa.getTipoVehiculo().getCodigo());
        s.setToleranciaMinutos(tarifa.getToleranciaMinutos());
        s.setValorMinimo(tarifa.getValorMinimo());
        s.setTopeDiario(tarifa.getTopeDiario());
        s.setDetalles(jsonMapper.writeValueAsString(ReglasTarifa.de(tarifa).reglas()));
        s.setCreadoEn(Instant.now());
        return snapshotRepository.save(s);
    }

    public ReglasTarifa reglas(Long ticketId) {
        TicketTarifaSnapshot s = snapshotRepository.findById(ticketId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tarifa del ticket", ticketId));
        return new ReglasTarifa(s.getToleranciaMinutos(), s.getValorMinimo(), s.getTopeDiario(),
                jsonMapper.readValue(s.getDetalles(), TIPO_REGLAS));
    }

    public Calculo calcular(Ticket ticket, Instant salida, Long descuentoId) {
        ReglasTarifa reglas = reglas(ticket.getId());
        ZoneId zona = ZoneId.of(ticket.getParqueadero().getZonaHoraria());
        Liquidacion l = CalculadoraTarifa.calcular(reglas, ticket.getFechaIngreso(), salida, zona);
        if (descuentoId == null) {
            return new Calculo(l, null, BigDecimal.ZERO.setScale(2), l.subtotal());
        }
        Descuento d = descuentoValido(descuentoId, ticket.getParqueadero().getId(), salida);
        BigDecimal valorDescuento = switch (d.getTipo()) {
            case PORCENTAJE -> l.subtotal().multiply(d.getValor()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            case MONTO_FIJO -> d.getValor().min(l.subtotal());
            case MINUTOS_GRATIS -> {
                Instant desde = ticket.getFechaIngreso().plusSeconds(d.getValor().longValue() * 60);
                BigDecimal conDescuento = desde.isBefore(salida)
                        ? CalculadoraTarifa.calcular(reglas, desde, salida, zona).subtotal() : BigDecimal.ZERO;
                yield l.subtotal().subtract(conDescuento).max(BigDecimal.ZERO);
            }
        };
        valorDescuento = valorDescuento.setScale(2, RoundingMode.HALF_UP);
        return new Calculo(l, d, valorDescuento, l.subtotal().subtract(valorDescuento));
    }

    private Descuento descuentoValido(Long id, Long parqueaderoId, Instant instante) {
        Descuento d = descuentoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Descuento", id));
        boolean deEsteParqueadero = d.getParqueaderoId() == null || Objects.equals(d.getParqueaderoId(), parqueaderoId);
        boolean vigente = (d.getVigenteDesde() == null || !instante.isBefore(d.getVigenteDesde()))
                && (d.getVigenteHasta() == null || instante.isBefore(d.getVigenteHasta()));
        if (!d.isActivo() || !deEsteParqueadero || !vigente) {
            throw new ReglaNegocioException("DESCUENTO_NO_DISPONIBLE",
                    "El descuento " + d.getCodigo() + " no está disponible en este parqueadero o no está vigente");
        }
        return d;
    }
}
