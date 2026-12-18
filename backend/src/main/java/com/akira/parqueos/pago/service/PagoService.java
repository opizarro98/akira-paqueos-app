package com.akira.parqueos.pago.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.caja.domain.Caja;
import com.akira.parqueos.caja.service.CajaService;
import com.akira.parqueos.catalogo.domain.MetodoPago;
import com.akira.parqueos.catalogo.repository.MetodoPagoRepository;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.pago.domain.EstadoPago;
import com.akira.parqueos.pago.domain.Pago;
import com.akira.parqueos.pago.domain.PagoDetalle;
import com.akira.parqueos.pago.dto.PagoDtos.AnulacionPagoRequest;
import com.akira.parqueos.pago.dto.PagoDtos.ComprobanteResponse;
import com.akira.parqueos.pago.dto.PagoDtos.DetallePagoRequest;
import com.akira.parqueos.pago.dto.PagoDtos.PagoRequest;
import com.akira.parqueos.pago.dto.PagoDtos.PagoResponse;
import com.akira.parqueos.pago.dto.PagoDtos.PagoResumenResponse;
import com.akira.parqueos.pago.repository.PagoRepository;
import com.akira.parqueos.seguridad.AutorizacionService;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import com.akira.parqueos.ticket.domain.EstadoTicket;
import com.akira.parqueos.ticket.domain.Ticket;
import com.akira.parqueos.ticket.dto.TicketDtos.TicketResponse;
import com.akira.parqueos.ticket.repository.TicketRepository;
import com.akira.parqueos.ticket.service.LiquidacionService;
import com.akira.parqueos.ticket.service.TicketService;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cobro de tickets. El valor se recalcula siempre en el servidor con la tarifa guardada en el
 * ticket; el pago queda en la caja abierta del cajero y finaliza el ticket en la misma transacción.
 */
@Service
@RequiredArgsConstructor
public class PagoService {

    private static final String ENTIDAD = "pagos";

    private final PagoRepository repository;
    private final TicketRepository ticketRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final UsuarioRepository usuarioRepository;
    private final LiquidacionService liquidacionService;
    private final TicketService ticketService;
    private final CajaService cajaService;
    private final AutorizacionService autorizacionService;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional
    public ComprobanteResponse registrar(PagoRequest req) {
        Long pid = contexto.parqueaderoActual();
        contexto.requierePermisoEn(pid, Permisos.PAGO_REGISTRAR);
        String clave = req.idempotencyKey().trim();
        Optional<Pago> previo = repository.findByIdempotencyKey(clave);
        if (previo.isPresent()) {
            return repetido(previo.get(), req.ticketId());
        }

        // Bloqueo del ticket: dos cobros simultáneos del mismo ticket se ejecutan en serie
        Ticket t = ticketRepository.bloquear(req.ticketId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Ticket", req.ticketId()));
        if (!t.getParqueadero().getId().equals(pid)) {
            throw new ReglaNegocioException("OTRO_PARQUEADERO", "El ticket pertenece a otro parqueadero");
        }
        previo = repository.findByIdempotencyKey(clave);
        if (previo.isPresent()) {
            // reintento concurrente con la misma clave que ya se confirmó
            return repetido(previo.get(), req.ticketId());
        }
        if (t.getEstado() != EstadoTicket.ACTIVO) {
            throw new ReglaNegocioException("TICKET_NO_ACTIVO",
                    "El ticket " + t.getNumero() + " está " + t.getEstado().name().toLowerCase());
        }
        Caja caja = cajaService.cajaParaCobro(pid);

        if (req.descuentoId() != null) {
            contexto.requierePermisoEn(pid, Permisos.DESCUENTO_APLICAR);
        }
        Instant ahora = Instant.now();
        LiquidacionService.Calculo c = liquidacionService.calcular(t, ahora, req.descuentoId());
        Usuario autorizaDescuento = null;
        if (c.descuento() != null && c.descuento().isRequiereAutorizacion()) {
            autorizaDescuento = autorizacionService.autorizar(req.autorizacion(), pid, Permisos.DESCUENTO_AUTORIZAR,
                    "El descuento " + c.descuento().getNombre());
        }

        Pago p = new Pago();
        p.setParqueadero(t.getParqueadero());
        p.setTicket(t);
        p.setCaja(caja);
        p.setIdempotencyKey(clave);
        p.setCliente(t.getCliente());
        p.setSubtotal(c.liquidacion().subtotal());
        p.setDescuento(c.descuento());
        p.setValorDescuento(c.valorDescuento());
        p.setDescuentoAutorizadoPor(autorizaDescuento);
        p.setTotal(c.total());
        p.setEstado(EstadoPago.CONFIRMADO);
        p.setFechaPago(ahora);
        p.setUsuario(usuarioRepository.getReferenceById(contexto.usuario().id()));
        agregarDetalles(p, req.detalles(), c.total(), ahora);
        p.setNumeroComprobante(ticketService.siguienteComprobante(t.getParqueadero()));
        try {
            repository.saveAndFlush(p);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException("El ticket " + t.getNumero() + " ya tiene un pago registrado");
        }
        cajaService.registrarCobro(caja, p);
        ticketService.finalizar(t, ahora, c.liquidacion().minutos(), c.liquidacion().subtotal(), c.valorDescuento(),
                c.total(), req.observaciones());

        PagoResponse respuesta = PagoResponse.de(p);
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.REGISTRO_PAGO).entidad(ENTIDAD).entidadId(p.getId()).parqueaderoId(pid)
                .descripcion("Cobro " + p.getNumeroComprobante() + " del ticket " + t.getNumero() + " (" + t.getPlaca()
                        + ") por $" + p.getTotal() + " en caja " + caja.getNumero()
                        + (autorizaDescuento == null ? "" : "; descuento autorizado por " + autorizaDescuento.getUsername()))
                .despues(resumenAuditoria(respuesta)).build());
        return new ComprobanteResponse(respuesta, TicketResponse.de(t), ticketService.encabezado(t.getParqueadero()));
    }

    @Transactional(readOnly = true)
    public ComprobanteResponse comprobante(Long id) {
        Pago p = visible(id);
        Ticket t = ticketRepository.findDetalleById(p.getTicket().getId()).orElseThrow();
        return new ComprobanteResponse(PagoResponse.de(p), TicketResponse.de(t),
                ticketService.encabezado(p.getParqueadero()));
    }

    /** Pagos del parqueadero. Quien no supervisa cajas solo ve sus propios cobros. */
    @Transactional(readOnly = true)
    public PaginaResponse<PagoResumenResponse> listar(Long cajaId, Long ticketId, EstadoPago estado, Pageable pageable) {
        Long pid = contexto.parqueaderoActual();
        UsuarioAutenticado u = contexto.usuario();
        boolean supervisa = u.tienePermisoEn(pid, Permisos.CAJA_SUPERVISAR) || u.tienePermisoEn(pid, Permisos.PAGO_ANULAR);
        if (!supervisa) {
            contexto.requierePermisoEn(pid, Permisos.PAGO_REGISTRAR);
        }
        Specification<Pago> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("parqueadero").get("id"), pid));
            if (!supervisa) {
                p.add(cb.equal(root.get("usuario").get("id"), u.id()));
            }
            if (cajaId != null) {
                p.add(cb.equal(root.get("caja").get("id"), cajaId));
            }
            if (ticketId != null) {
                p.add(cb.equal(root.get("ticket").get("id"), ticketId));
            }
            if (estado != null) {
                p.add(cb.equal(root.get("estado"), estado));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PaginaResponse.de(repository.findAll(spec, PageRequest.of(pageable.getPageNumber(),
                        Math.min(pageable.getPageSize(), 100), Sort.by(Sort.Direction.DESC, "fechaPago"))),
                PagoResumenResponse::de);
    }

    /**
     * Anula un pago (devolución): revierte sus ingresos en la caja, que debe seguir abierta.
     * El ticket permanece finalizado porque el vehículo ya salió; queda anotado.
     */
    @Transactional
    public PagoResponse anular(Long id, AnulacionPagoRequest req) {
        Pago p = visible(id);
        Long pid = contexto.parqueaderoActual();
        if (!p.getParqueadero().getId().equals(pid)) {
            throw new ReglaNegocioException("OTRO_PARQUEADERO", "El pago pertenece a otro parqueadero");
        }
        if (p.getEstado() != EstadoPago.CONFIRMADO) {
            throw new ReglaNegocioException("PAGO_ANULADO", "El pago " + p.getNumeroComprobante() + " ya está anulado");
        }
        String motivo = req.motivo().trim();
        Usuario autorizante = autorizacionService.autorizar(req.autorizacion(), pid, Permisos.PAGO_ANULAR,
                "La anulación de un pago");
        Map<String, Object> antes = resumenAuditoria(PagoResponse.de(p));
        cajaService.revertirCobro(p, autorizante, motivo);

        Instant ahora = Instant.now();
        p.setEstado(EstadoPago.ANULADO);
        p.setAnuladoPor(autorizante);
        p.setAnuladoEn(ahora);
        p.setMotivoAnulacion(motivo);
        Ticket t = p.getTicket();
        String nota = "Pago " + p.getNumeroComprobante() + " anulado: " + motivo;
        String obs = t.getObservaciones() == null ? nota : t.getObservaciones() + " | " + nota;
        t.setObservaciones(obs.length() > 500 ? obs.substring(0, 500) : obs);
        repository.flush();

        PagoResponse respuesta = PagoResponse.de(p);
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.ANULACION_PAGO).entidad(ENTIDAD).entidadId(p.getId()).parqueaderoId(pid)
                .descripcion("Anulación del pago " + p.getNumeroComprobante() + " ($" + p.getTotal() + ") autorizada por "
                        + autorizante.getUsername() + ": " + motivo)
                .antes(antes).despues(resumenAuditoria(respuesta)).build());
        return respuesta;
    }

    // ------------------------------------------------------------------ auxiliares

    private void agregarDetalles(Pago p, List<DetallePagoRequest> detalles, BigDecimal total, Instant ahora) {
        BigDecimal suma = BigDecimal.ZERO;
        for (DetallePagoRequest d : detalles) {
            MetodoPago metodo = metodoPagoRepository.findById(d.metodoPagoId()).filter(MetodoPago::isActivo)
                    .orElseThrow(() -> new ReglaNegocioException("METODO_PAGO_INVALIDO", "Método de pago no disponible"));
            BigDecimal monto = d.monto().setScale(2, RoundingMode.HALF_UP);
            PagoDetalle det = new PagoDetalle();
            det.setMetodoPago(metodo);
            det.setMonto(monto);
            det.setCreadoEn(ahora);
            if (metodo.isPermiteVuelto()) {
                BigDecimal recibido = d.montoRecibido() == null ? monto : d.montoRecibido().setScale(2, RoundingMode.HALF_UP);
                if (recibido.compareTo(monto) < 0) {
                    throw new ReglaNegocioException("MONTO_INSUFICIENTE",
                            "El valor recibido ($" + recibido + ") es menor que el monto a pagar ($" + monto + ")");
                }
                det.setMontoRecibido(recibido);
                det.setVuelto(recibido.subtract(monto));
            } else {
                det.setVuelto(BigDecimal.ZERO.setScale(2));
            }
            String referencia = d.referencia() == null || d.referencia().isBlank() ? null : d.referencia().trim();
            if (metodo.isRequiereReferencia() && referencia == null) {
                throw new ReglaNegocioException("REFERENCIA_REQUERIDA",
                        "Ingrese la referencia de la transacción (" + metodo.getNombre() + ")");
            }
            det.setReferencia(referencia);
            p.agregarDetalle(det);
            suma = suma.add(monto);
        }
        if (suma.compareTo(total) != 0) {
            throw new ReglaNegocioException("MONTO_NO_COINCIDE", "El total a pagar es $" + total
                    + " y las formas de pago suman $" + suma + ". Actualice el cálculo e intente de nuevo");
        }
    }

    private ComprobanteResponse repetido(Pago previo, Long ticketId) {
        if (!previo.getTicket().getId().equals(ticketId)) {
            throw new ConflictoException("La clave de idempotencia ya se usó para otro ticket");
        }
        return comprobante(previo.getId());
    }

    private Pago visible(Long id) {
        Pago p = repository.findDetalleById(id).orElseThrow(() -> new RecursoNoEncontradoException("Pago", id));
        Long pid = p.getParqueadero().getId();
        UsuarioAutenticado u = contexto.usuario();
        boolean propio = p.getUsuario().getId().equals(u.id());
        if (!(propio && u.tienePermisoEn(pid, Permisos.PAGO_REGISTRAR))
                && !u.tienePermisoEn(pid, Permisos.CAJA_SUPERVISAR) && !u.tienePermisoEn(pid, Permisos.PAGO_ANULAR)
                && !u.tienePermisoEn(pid, Permisos.TICKET_REIMPRIMIR)) {
            contexto.requierePermisoEn(pid, Permisos.CAJA_SUPERVISAR);
        }
        return p;
    }

    private static Map<String, Object> resumenAuditoria(PagoResponse p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("comprobante", p.numeroComprobante());
        m.put("ticket", p.ticketNumero());
        m.put("caja", p.cajaNumero());
        m.put("subtotal", p.subtotal());
        m.put("descuento", p.descuentoCodigo());
        m.put("valorDescuento", p.valorDescuento());
        m.put("total", p.total());
        m.put("estado", p.estado());
        m.put("formas", p.detalles().stream().map(d -> d.metodoPago() + " $" + d.monto()).toList());
        return m;
    }
}
