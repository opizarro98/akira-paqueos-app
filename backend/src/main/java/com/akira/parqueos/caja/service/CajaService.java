package com.akira.parqueos.caja.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.caja.domain.Caja;
import com.akira.parqueos.caja.domain.CajaCierre;
import com.akira.parqueos.caja.domain.CajaMovimiento;
import com.akira.parqueos.caja.domain.EstadoCaja;
import com.akira.parqueos.caja.domain.Naturaleza;
import com.akira.parqueos.caja.domain.TipoMovimiento;
import com.akira.parqueos.caja.dto.CajaDtos.AperturaRequest;
import com.akira.parqueos.caja.dto.CajaDtos.CajaDetalleResponse;
import com.akira.parqueos.caja.dto.CajaDtos.CajaHistorialResponse;
import com.akira.parqueos.caja.dto.CajaDtos.CajaResponse;
import com.akira.parqueos.caja.dto.CajaDtos.CierreRequest;
import com.akira.parqueos.caja.dto.CajaDtos.CierreResponse;
import com.akira.parqueos.caja.dto.CajaDtos.MovimientoRequest;
import com.akira.parqueos.caja.dto.CajaDtos.MovimientoResponse;
import com.akira.parqueos.caja.dto.CajaDtos.ResumenCaja;
import com.akira.parqueos.caja.dto.CajaDtos.ReversoRequest;
import com.akira.parqueos.caja.repository.CajaCierreRepository;
import com.akira.parqueos.caja.repository.CajaMovimientoRepository;
import com.akira.parqueos.caja.repository.CajaRepository;
import com.akira.parqueos.catalogo.domain.CategoriaMetodoPago;
import com.akira.parqueos.catalogo.domain.MetodoPago;
import com.akira.parqueos.catalogo.repository.MetodoPagoRepository;
import com.akira.parqueos.catalogo.service.ConfiguracionService;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.pago.domain.EstadoPago;
import com.akira.parqueos.pago.domain.Pago;
import com.akira.parqueos.pago.domain.PagoDetalle;
import com.akira.parqueos.pago.repository.PagoRepository;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.domain.TipoSecuencia;
import com.akira.parqueos.parqueadero.repository.ParqueaderoRepository;
import com.akira.parqueos.parqueadero.repository.SecuenciaRepository;
import com.akira.parqueos.seguridad.AutorizacionService;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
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
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sesiones de caja: apertura, movimientos manuales, reversos, arqueo y cierre.
 * Los movimientos nunca se modifican ni eliminan; los errores se corrigen con un REVERSO.
 * El saldo esperado es el efectivo que debe haber físicamente en la caja.
 */
@Service
@RequiredArgsConstructor
public class CajaService {

    private static final String ENTIDAD = "cajas";
    private static final String CLAVE_TOLERANCIA = "caja.diferencia_tolerada";
    private static final Set<TipoMovimiento> SALIDAS = Set.of(TipoMovimiento.EGRESO, TipoMovimiento.RETIRO,
            TipoMovimiento.GASTO_OPERATIVO);
    private static final TypeReference<LinkedHashMap<String, Integer>> TIPO_ARQUEO = new TypeReference<>() {
    };

    private final CajaRepository repository;
    private final CajaMovimientoRepository movimientoRepository;
    private final CajaCierreRepository cierreRepository;
    private final PagoRepository pagoRepository;
    private final ParqueaderoRepository parqueaderoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final SecuenciaRepository secuenciaRepository;
    private final ConfiguracionService configuracionService;
    private final AutorizacionService autorizacionService;
    private final TicketService ticketService;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;
    private final JsonMapper jsonMapper;

    // ------------------------------------------------------------------ apertura y consulta

    @Transactional
    public CajaDetalleResponse abrir(AperturaRequest req) {
        Long pid = contexto.parqueaderoActual();
        contexto.requierePermisoEn(pid, Permisos.CAJA_OPERAR);
        Parqueadero parqueadero = parqueaderoRepository.findById(pid)
                .orElseThrow(() -> new RecursoNoEncontradoException("Parqueadero", pid));
        if (!parqueadero.isActivo()) {
            throw new ReglaNegocioException("PARQUEADERO_INACTIVO", "El parqueadero está inactivo");
        }
        Long uid = contexto.usuario().id();
        repository.findByParqueaderoIdAndUsuarioIdAndEstado(pid, uid, EstadoCaja.ABIERTA).ifPresent(c -> {
            throw cajaYaAbierta(c.getNumero());
        });
        Caja c = new Caja();
        c.setParqueadero(parqueadero);
        c.setNumero(String.format("CJ-%06d", secuenciaRepository.siguiente(pid, TipoSecuencia.CAJA)));
        c.setUsuario(usuarioRepository.getReferenceById(uid));
        c.setEstado(EstadoCaja.ABIERTA);
        c.setFechaApertura(Instant.now());
        c.setMontoInicial(req.montoInicial().setScale(2, RoundingMode.HALF_UP));
        c.setObservacionesApertura(vacioANull(req.observaciones()));
        try {
            repository.saveAndFlush(c);
        } catch (DataIntegrityViolationException e) {
            // índice único parcial: una sola caja abierta por cajero y parqueadero
            throw cajaYaAbierta(null);
        }
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.APERTURA_CAJA).entidad(ENTIDAD).entidadId(c.getId()).parqueaderoId(pid)
                .descripcion("Apertura de caja " + c.getNumero() + " con $" + c.getMontoInicial())
                .despues(Map.of("numero", c.getNumero(), "montoInicial", c.getMontoInicial())).build());
        return detalle(c);
    }

    /** Caja abierta del usuario en el parqueadero seleccionado, si tiene una. */
    @Transactional(readOnly = true)
    public Optional<CajaDetalleResponse> actual() {
        Long pid = contexto.parqueaderoActual();
        contexto.requiereAcceso(pid);
        return repository.findByParqueaderoIdAndUsuarioIdAndEstado(pid, contexto.usuario().id(), EstadoCaja.ABIERTA)
                .map(this::detalle);
    }

    @Transactional(readOnly = true)
    public CajaDetalleResponse obtener(Long id) {
        return detalle(visible(id));
    }

    @Transactional(readOnly = true)
    public List<MovimientoResponse> movimientos(Long cajaId) {
        Caja c = cajaId == null ? cajaAbiertaPropia(contexto.parqueaderoActual()) : visible(cajaId);
        List<CajaMovimiento> movs = movimientoRepository.findByCajaIdOrderByFechaAscIdAsc(c.getId());
        Set<Long> revertidos = movs.stream().filter(m -> m.getMovimientoRevertido() != null)
                .map(m -> m.getMovimientoRevertido().getId()).collect(Collectors.toSet());
        return movs.stream().map(m -> MovimientoResponse.de(m, revertidos.contains(m.getId()))).toList();
    }

    /** Historial: un supervisor ve todas las cajas del parqueadero; un cajero solo las suyas. */
    @Transactional(readOnly = true)
    public PaginaResponse<CajaHistorialResponse> listar(EstadoCaja estado, Long usuarioId, Instant desde, Instant hasta,
                                                        Pageable pageable) {
        Long pid = contexto.parqueaderoActual();
        UsuarioAutenticado u = contexto.usuario();
        boolean supervisa = u.tienePermisoEn(pid, Permisos.CAJA_SUPERVISAR);
        if (!supervisa) {
            contexto.requierePermisoEn(pid, Permisos.CAJA_OPERAR);
        }
        Long filtroUsuario = supervisa ? usuarioId : u.id();
        Specification<Caja> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("parqueadero").get("id"), pid));
            if (filtroUsuario != null) {
                p.add(cb.equal(root.get("usuario").get("id"), filtroUsuario));
            }
            if (estado != null) {
                p.add(cb.equal(root.get("estado"), estado));
            }
            if (desde != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("fechaApertura"), desde));
            }
            if (hasta != null) {
                p.add(cb.lessThan(root.get("fechaApertura"), hasta));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
        Page<Caja> pagina = repository.findAll(spec, PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), 100), Sort.by(Sort.Direction.DESC, "fechaApertura")));
        Map<Long, CajaCierre> cierres = cierreRepository.findByCajaIdIn(pagina.map(Caja::getId).toList()).stream()
                .collect(Collectors.toMap(ci -> ci.getCaja().getId(), Function.identity()));
        return PaginaResponse.de(pagina, c -> {
            CajaCierre ci = cierres.get(c.getId());
            return new CajaHistorialResponse(c.getId(), c.getNumero(), c.getUsuario().getUsername(),
                    c.getUsuario().nombreCompleto(), c.getEstado(), c.getFechaApertura(), c.getFechaCierre(),
                    c.getMontoInicial(), ci == null ? null : ci.getSaldoEsperado(),
                    ci == null ? null : ci.getSaldoDeclarado(), ci == null ? null : ci.getDiferencia(),
                    ci == null ? null : ci.getCantidadTickets());
        });
    }

    // ------------------------------------------------------------------ movimientos manuales

    @Transactional
    public MovimientoResponse registrarMovimiento(MovimientoRequest req) {
        Long pid = contexto.parqueaderoActual();
        contexto.requierePermisoEn(pid, Permisos.CAJA_OPERAR);
        Caja caja = bloquearAbiertaPropia(pid);
        BigDecimal monto = req.monto().setScale(2, RoundingMode.HALF_UP);

        Naturaleza naturaleza;
        Usuario autorizante = null;
        OperacionAuditoria operacion = OperacionAuditoria.MOVIMIENTO_CAJA;
        switch (req.tipo()) {
            case EGRESO, RETIRO, GASTO_OPERATIVO -> {
                contexto.requierePermisoEn(pid, Permisos.CAJA_MOVIMIENTO);
                naturaleza = Naturaleza.SALIDA;
                if (req.tipo() == TipoMovimiento.RETIRO) {
                    operacion = OperacionAuditoria.RETIRO_CAJA;
                }
            }
            case INGRESO_MANUAL -> {
                naturaleza = Naturaleza.ENTRADA;
                autorizante = autorizacionService.autorizar(req.autorizacion(), pid, Permisos.CAJA_AJUSTE_AUTORIZAR,
                        "Un ingreso manual");
            }
            case AJUSTE -> {
                if (req.naturaleza() == null) {
                    throw new ReglaNegocioException("NATURALEZA_REQUERIDA",
                            "Indique si el ajuste suma (ENTRADA) o resta (SALIDA) efectivo");
                }
                naturaleza = req.naturaleza();
                autorizante = autorizacionService.autorizar(req.autorizacion(), pid, Permisos.CAJA_AJUSTE_AUTORIZAR,
                        "Un ajuste de caja");
                operacion = OperacionAuditoria.AJUSTE_CAJA;
            }
            default -> throw new ReglaNegocioException("TIPO_MOVIMIENTO_INVALIDO",
                    "Los cobros y reversos no se registran manualmente");
        }
        if (naturaleza == Naturaleza.SALIDA) {
            validarEfectivoDisponible(caja, monto);
        }
        CajaMovimiento m = nuevoMovimiento(caja, req.tipo(), naturaleza, efectivo(), monto, req.concepto().trim(),
                vacioANull(req.referencia()), autorizante);
        movimientoRepository.save(m);
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(operacion).entidad("cajas_movimientos").entidadId(m.getId()).parqueaderoId(pid)
                .descripcion(req.tipo() + " de $" + monto + " en caja " + caja.getNumero() + ": " + m.getConcepto()
                        + (autorizante == null ? "" : " (autorizó " + autorizante.getUsername() + ")"))
                .despues(resumenMovimiento(m)).build());
        return MovimientoResponse.de(m, false);
    }

    /** Revierte un movimiento manual con un movimiento de signo contrario. Requiere autorización. */
    @Transactional
    public MovimientoResponse revertir(Long movimientoId, ReversoRequest req) {
        CajaMovimiento original = movimientoRepository.findById(movimientoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Movimiento de caja", movimientoId));
        Caja caja = bloquear(original.getCaja().getId());
        Long pid = validarCajaOperable(caja);
        if (original.getTipo() == TipoMovimiento.INGRESO_COBRO || original.getTipo() == TipoMovimiento.REVERSO) {
            throw new ReglaNegocioException("REVERSO_NO_PERMITIDO", original.getTipo() == TipoMovimiento.INGRESO_COBRO
                    ? "Los cobros se revierten anulando el pago" : "Un reverso no se puede revertir");
        }
        if (movimientoRepository.existsByMovimientoRevertidoId(original.getId())) {
            throw new ReglaNegocioException("MOVIMIENTO_YA_REVERTIDO", "El movimiento ya fue revertido");
        }
        Usuario autorizante = autorizacionService.autorizar(req.autorizacion(), pid, Permisos.CAJA_AJUSTE_AUTORIZAR,
                "El reverso de un movimiento");
        CajaMovimiento reverso = reversoDe(caja, original, "Reverso: " + req.motivo().trim(), autorizante);
        movimientoRepository.save(reverso);
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.AJUSTE_CAJA).entidad("cajas_movimientos").entidadId(reverso.getId())
                .parqueaderoId(pid)
                .descripcion("Reverso del movimiento " + original.getId() + " (" + original.getTipo() + " $"
                        + original.getMonto() + ") en caja " + caja.getNumero() + ": " + req.motivo().trim())
                .antes(resumenMovimiento(original)).despues(resumenMovimiento(reverso)).build());
        return MovimientoResponse.de(reverso, false);
    }

    // ------------------------------------------------------------------ arqueo y cierre

    @Transactional
    public CajaDetalleResponse cerrar(CierreRequest req) {
        Long pid = contexto.parqueaderoActual();
        UsuarioAutenticado u = contexto.usuario();
        Caja caja = req.cajaId() == null ? bloquearAbiertaPropia(pid) : bloquear(req.cajaId());
        if (!caja.getParqueadero().getId().equals(pid)) {
            throw new ReglaNegocioException("OTRO_PARQUEADERO", "La caja pertenece a otro parqueadero");
        }
        boolean propia = caja.getUsuario().getId().equals(u.id());
        contexto.requierePermisoEn(pid, propia ? Permisos.CAJA_OPERAR : Permisos.CAJA_SUPERVISAR);
        if (caja.getEstado() != EstadoCaja.ABIERTA) {
            throw new ReglaNegocioException("CAJA_CERRADA", "La caja " + caja.getNumero() + " ya está cerrada");
        }
        BigDecimal declarado = req.saldoDeclarado().setScale(2, RoundingMode.HALF_UP);
        Map<String, Integer> arqueo = validarArqueo(req.detalleArqueo(), declarado);

        ResumenCaja r = resumen(caja);
        BigDecimal diferencia = declarado.subtract(r.saldoEsperado());
        BigDecimal tolerada = diferenciaTolerada(pid);
        String observaciones = vacioANull(req.observaciones());
        Usuario supervisor = propia ? null : usuarioRepository.getReferenceById(u.id());
        if (diferencia.signum() != 0 && observaciones == null) {
            throw new ReglaNegocioException("OBSERVACION_REQUERIDA",
                    "Hay una diferencia de $" + diferencia + ": explique el descuadre en las observaciones");
        }
        if (diferencia.abs().compareTo(tolerada) > 0) {
            supervisor = autorizacionService.autorizar(req.autorizacion(), pid, Permisos.CAJA_SUPERVISAR,
                    "Un descuadre de $" + diferencia);
        }

        Instant ahora = Instant.now();
        CajaCierre ci = new CajaCierre();
        ci.setCaja(caja);
        ci.setSaldoInicial(r.saldoInicial());
        ci.setTotalEfectivo(r.totalEfectivo());
        ci.setTotalTarjeta(r.totalTarjeta());
        ci.setTotalTransferencia(r.totalTransferencia());
        ci.setTotalOtros(r.totalOtros());
        ci.setTotalIngresosManuales(r.totalIngresosManuales());
        ci.setTotalEgresos(r.totalEgresos().add(r.totalGastos()));
        ci.setTotalRetiros(r.totalRetiros());
        ci.setTotalAjustes(r.totalAjustes());
        ci.setSaldoEsperado(r.saldoEsperado());
        ci.setSaldoDeclarado(declarado);
        ci.setDiferencia(diferencia);
        ci.setDetalleArqueo(arqueo == null ? null : jsonMapper.writeValueAsString(arqueo));
        ci.setCantidadTickets((int) r.cantidadPagos());
        ci.setObservaciones(observaciones);
        ci.setUsuario(usuarioRepository.getReferenceById(u.id()));
        ci.setSupervisadoPor(supervisor);
        ci.setFechaCierre(ahora);
        cierreRepository.save(ci);

        caja.setEstado(EstadoCaja.CERRADA);
        caja.setFechaCierre(ahora);
        repository.flush();

        Map<String, Object> despues = new LinkedHashMap<>();
        despues.put("saldoEsperado", r.saldoEsperado());
        despues.put("saldoDeclarado", declarado);
        despues.put("diferencia", diferencia);
        despues.put("totalCobrado", r.totalCobrado());
        despues.put("pagos", r.cantidadPagos());
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.CIERRE_CAJA).entidad(ENTIDAD).entidadId(caja.getId()).parqueaderoId(pid)
                .descripcion("Cierre de caja " + caja.getNumero() + (propia ? "" : " de " + caja.getUsuario().getUsername())
                        + ": esperado $" + r.saldoEsperado() + ", declarado $" + declarado + ", diferencia $" + diferencia
                        + (supervisor == null ? "" : " (supervisó " + supervisor.getUsername() + ")"))
                .despues(despues).build());
        return detalle(caja);
    }

    // ------------------------------------------------------------------ uso desde pagos

    /** Caja abierta del usuario actual, bloqueada para registrar un cobro. */
    public Caja cajaParaCobro(Long pid) {
        return bloquearAbiertaPropia(pid);
    }

    /** Un movimiento INGRESO_COBRO por cada forma de pago (el monto aplicado, no el recibido). */
    public void registrarCobro(Caja caja, Pago pago) {
        for (PagoDetalle d : pago.getDetalles()) {
            movimientoRepository.save(nuevoMovimiento(caja, TipoMovimiento.INGRESO_COBRO, Naturaleza.ENTRADA,
                    d.getMetodoPago(), d.getMonto(), "Cobro ticket " + pago.getTicket().getNumero() + " ("
                            + pago.getNumeroComprobante() + ")", d.getReferencia(), null, pago));
        }
    }

    /** Revierte los ingresos de un pago anulado (devolución al cliente). La caja debe estar abierta. */
    public void revertirCobro(Pago pago, Usuario autorizante, String motivo) {
        Caja caja = bloquear(pago.getCaja().getId());
        if (caja.getEstado() != EstadoCaja.ABIERTA) {
            throw new ReglaNegocioException("CAJA_CERRADA",
                    "El pago pertenece a la caja " + caja.getNumero() + ", que ya está cerrada");
        }
        List<CajaMovimiento> ingresos = movimientoRepository.findByPagoIdAndTipo(pago.getId(),
                TipoMovimiento.INGRESO_COBRO);
        BigDecimal efectivo = ingresos.stream()
                .filter(m -> m.getMetodoPago().getCategoria() == CategoriaMetodoPago.EFECTIVO)
                .map(CajaMovimiento::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (efectivo.signum() > 0) {
            validarEfectivoDisponible(caja, efectivo);
        }
        for (CajaMovimiento m : ingresos) {
            CajaMovimiento r = reversoDe(caja, m, "Anulación de " + pago.getNumeroComprobante() + ": " + motivo,
                    autorizante);
            r.setPago(pago);
            movimientoRepository.save(r);
        }
    }

    // ------------------------------------------------------------------ cálculos

    /** Totales de la caja a partir de sus movimientos (un REVERSO cuenta en la categoría del movimiento original). */
    public ResumenCaja resumen(Caja caja) {
        List<CajaMovimiento> movs = movimientoRepository.findByCajaIdOrderByFechaAscIdAsc(caja.getId());
        BigDecimal efectivo = BigDecimal.ZERO;
        BigDecimal tarjeta = BigDecimal.ZERO;
        BigDecimal transferencia = BigDecimal.ZERO;
        BigDecimal otros = BigDecimal.ZERO;
        BigDecimal manuales = BigDecimal.ZERO;
        BigDecimal egresos = BigDecimal.ZERO;
        BigDecimal gastos = BigDecimal.ZERO;
        BigDecimal retiros = BigDecimal.ZERO;
        BigDecimal ajustes = BigDecimal.ZERO;
        BigDecimal saldo = caja.getMontoInicial();
        for (CajaMovimiento m : movs) {
            BigDecimal valor = m.getNaturaleza() == Naturaleza.ENTRADA ? m.getMonto() : m.getMonto().negate();
            CategoriaMetodoPago categoria = m.getMetodoPago().getCategoria();
            if (categoria == CategoriaMetodoPago.EFECTIVO) {
                saldo = saldo.add(valor);
            }
            TipoMovimiento base = m.getTipo() == TipoMovimiento.REVERSO ? m.getMovimientoRevertido().getTipo()
                    : m.getTipo();
            switch (base) {
                case INGRESO_COBRO -> {
                    switch (categoria) {
                        case EFECTIVO -> efectivo = efectivo.add(valor);
                        case TARJETA -> tarjeta = tarjeta.add(valor);
                        case TRANSFERENCIA -> transferencia = transferencia.add(valor);
                        default -> otros = otros.add(valor);
                    }
                }
                case INGRESO_MANUAL -> manuales = manuales.add(valor);
                case EGRESO -> egresos = egresos.subtract(valor);
                case GASTO_OPERATIVO -> gastos = gastos.subtract(valor);
                case RETIRO -> retiros = retiros.subtract(valor);
                case AJUSTE -> ajustes = ajustes.add(valor);
                case REVERSO -> {
                    // un reverso siempre apunta a un movimiento que no es reverso
                }
            }
        }
        return new ResumenCaja(caja.getMontoInicial(), efectivo, tarjeta, transferencia, otros,
                efectivo.add(tarjeta).add(transferencia).add(otros), manuales, egresos, gastos, retiros, ajustes, saldo,
                pagoRepository.countByCajaIdAndEstado(caja.getId(), EstadoPago.CONFIRMADO), movs.size());
    }

    // ------------------------------------------------------------------ auxiliares

    private CajaDetalleResponse detalle(Caja c) {
        CierreResponse cierre = cierreRepository.findByCajaId(c.getId()).map(this::cierre).orElse(null);
        return new CajaDetalleResponse(CajaResponse.de(c), resumen(c), cierre,
                diferenciaTolerada(c.getParqueadero().getId()), ticketService.encabezado(c.getParqueadero()));
    }

    private CierreResponse cierre(CajaCierre ci) {
        Map<String, Integer> arqueo = ci.getDetalleArqueo() == null ? null
                : jsonMapper.readValue(ci.getDetalleArqueo(), TIPO_ARQUEO);
        return new CierreResponse(ci.getId(), ci.getSaldoInicial(), ci.getTotalEfectivo(), ci.getTotalTarjeta(),
                ci.getTotalTransferencia(), ci.getTotalOtros(), ci.getTotalIngresosManuales(), ci.getTotalEgresos(),
                ci.getTotalRetiros(), ci.getTotalAjustes(), ci.getSaldoEsperado(), ci.getSaldoDeclarado(),
                ci.getDiferencia(), arqueo, ci.getCantidadTickets(), ci.getObservaciones(),
                ci.getUsuario().getUsername(),
                ci.getSupervisadoPor() == null ? null : ci.getSupervisadoPor().getUsername(), ci.getFechaCierre());
    }

    /** Caja visible para el usuario: la propia (CAJA_OPERAR) o cualquiera del parqueadero (CAJA_SUPERVISAR). */
    private Caja visible(Long id) {
        Caja c = repository.findDetalleById(id).orElseThrow(() -> new RecursoNoEncontradoException("Caja", id));
        boolean propia = c.getUsuario().getId().equals(contexto.usuario().id());
        contexto.requierePermisoEn(c.getParqueadero().getId(),
                propia ? Permisos.CAJA_OPERAR : Permisos.CAJA_SUPERVISAR);
        return c;
    }

    private Caja cajaAbiertaPropia(Long pid) {
        contexto.requiereAcceso(pid);
        return repository.findByParqueaderoIdAndUsuarioIdAndEstado(pid, contexto.usuario().id(), EstadoCaja.ABIERTA)
                .orElseThrow(() -> new ReglaNegocioException("CAJA_NO_ABIERTA",
                        "Debe abrir su caja antes de registrar cobros o movimientos"));
    }

    private Caja bloquearAbiertaPropia(Long pid) {
        Caja c = bloquear(cajaAbiertaPropia(pid).getId());
        if (c.getEstado() != EstadoCaja.ABIERTA) {
            // se cerró mientras se esperaba el bloqueo
            throw new ReglaNegocioException("CAJA_NO_ABIERTA", "Su caja acaba de cerrarse");
        }
        return c;
    }

    private Caja bloquear(Long id) {
        return repository.bloquear(id).orElseThrow(() -> new RecursoNoEncontradoException("Caja", id));
    }

    /** La caja debe estar abierta, en el parqueadero actual, y ser propia o el usuario debe supervisar. */
    private Long validarCajaOperable(Caja caja) {
        Long pid = contexto.parqueaderoActual();
        if (!caja.getParqueadero().getId().equals(pid)) {
            throw new ReglaNegocioException("OTRO_PARQUEADERO", "La caja pertenece a otro parqueadero");
        }
        boolean propia = caja.getUsuario().getId().equals(contexto.usuario().id());
        contexto.requierePermisoEn(pid, propia ? Permisos.CAJA_OPERAR : Permisos.CAJA_SUPERVISAR);
        if (caja.getEstado() != EstadoCaja.ABIERTA) {
            throw new ReglaNegocioException("CAJA_CERRADA", "La caja " + caja.getNumero() + " ya está cerrada");
        }
        return pid;
    }

    private void validarEfectivoDisponible(Caja caja, BigDecimal monto) {
        BigDecimal saldo = resumen(caja).saldoEsperado();
        if (monto.compareTo(saldo) > 0) {
            throw new ReglaNegocioException("EFECTIVO_INSUFICIENTE",
                    "La caja solo tiene $" + saldo + " en efectivo");
        }
    }

    /** Valida el conteo por denominación: debe sumar exactamente el saldo declarado. */
    private static Map<String, Integer> validarArqueo(Map<String, Integer> detalle, BigDecimal declarado) {
        if (detalle == null || detalle.isEmpty()) {
            return null;
        }
        Map<String, Integer> limpio = new LinkedHashMap<>();
        BigDecimal suma = BigDecimal.ZERO;
        for (Map.Entry<String, Integer> e : detalle.entrySet()) {
            BigDecimal denominacion;
            try {
                denominacion = new BigDecimal(e.getKey().trim());
            } catch (NumberFormatException ex) {
                throw new ReglaNegocioException("ARQUEO_INVALIDO", "Denominación inválida: " + e.getKey());
            }
            int cantidad = e.getValue() == null ? 0 : e.getValue();
            if (denominacion.signum() <= 0 || cantidad < 0) {
                throw new ReglaNegocioException("ARQUEO_INVALIDO", "Denominación o cantidad inválida: " + e.getKey());
            }
            if (cantidad > 0) {
                limpio.put(denominacion.stripTrailingZeros().toPlainString(), cantidad);
                suma = suma.add(denominacion.multiply(BigDecimal.valueOf(cantidad)));
            }
        }
        if (suma.compareTo(declarado) != 0) {
            throw new ReglaNegocioException("ARQUEO_INCONSISTENTE",
                    "El conteo suma $" + suma.setScale(2, RoundingMode.HALF_UP) + " y se declaró $" + declarado);
        }
        return limpio;
    }

    private BigDecimal diferenciaTolerada(Long pid) {
        return configuracionService.valor(pid, CLAVE_TOLERANCIA).map(v -> {
            try {
                return new BigDecimal(v.trim()).abs().setScale(2, RoundingMode.HALF_UP);
            } catch (NumberFormatException e) {
                return BigDecimal.ZERO.setScale(2);
            }
        }).orElse(BigDecimal.ZERO.setScale(2));
    }

    private MetodoPago efectivo() {
        return metodoPagoRepository.findFirstByCategoriaOrderByOrdenAsc(CategoriaMetodoPago.EFECTIVO)
                .orElseThrow(() -> new ReglaNegocioException("SIN_METODO_EFECTIVO",
                        "No hay un método de pago de categoría EFECTIVO configurado"));
    }

    private CajaMovimiento reversoDe(Caja caja, CajaMovimiento original, String concepto, Usuario autorizante) {
        Naturaleza contraria = original.getNaturaleza() == Naturaleza.ENTRADA ? Naturaleza.SALIDA : Naturaleza.ENTRADA;
        if (contraria == Naturaleza.SALIDA && original.getMetodoPago().getCategoria() == CategoriaMetodoPago.EFECTIVO
                && original.getPago() == null) {
            validarEfectivoDisponible(caja, original.getMonto());
        }
        CajaMovimiento r = nuevoMovimiento(caja, TipoMovimiento.REVERSO, contraria, original.getMetodoPago(),
                original.getMonto(), concepto.length() > 300 ? concepto.substring(0, 300) : concepto,
                original.getReferencia(), autorizante);
        r.setMovimientoRevertido(original);
        return r;
    }

    private CajaMovimiento nuevoMovimiento(Caja caja, TipoMovimiento tipo, Naturaleza naturaleza, MetodoPago metodo,
                                           BigDecimal monto, String concepto, String referencia, Usuario autorizante) {
        return nuevoMovimiento(caja, tipo, naturaleza, metodo, monto, concepto, referencia, autorizante, null);
    }

    private CajaMovimiento nuevoMovimiento(Caja caja, TipoMovimiento tipo, Naturaleza naturaleza, MetodoPago metodo,
                                           BigDecimal monto, String concepto, String referencia, Usuario autorizante,
                                           Pago pago) {
        CajaMovimiento m = new CajaMovimiento();
        m.setCaja(caja);
        m.setTipo(tipo);
        m.setNaturaleza(naturaleza);
        m.setMetodoPago(metodo);
        m.setMonto(monto);
        m.setPago(pago);
        m.setConcepto(concepto);
        m.setReferencia(referencia);
        m.setUsuario(usuarioRepository.getReferenceById(contexto.usuario().id()));
        m.setAutorizadoPor(autorizante);
        m.setFecha(Instant.now());
        return m;
    }

    private static Map<String, Object> resumenMovimiento(CajaMovimiento m) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("tipo", m.getTipo());
        r.put("naturaleza", m.getNaturaleza());
        r.put("monto", m.getMonto());
        r.put("concepto", m.getConcepto());
        r.put("referencia", m.getReferencia());
        return r;
    }

    private static ReglaNegocioException cajaYaAbierta(String numero) {
        return new ReglaNegocioException("CAJA_YA_ABIERTA", numero == null
                ? "Ya tiene una caja abierta en este parqueadero"
                : "Ya tiene abierta la caja " + numero + " en este parqueadero");
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
