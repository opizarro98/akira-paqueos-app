package com.akira.parqueos.ticket.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import com.akira.parqueos.catalogo.repository.TipoVehiculoRepository;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.parqueadero.domain.EspacioParqueadero;
import com.akira.parqueos.parqueadero.domain.EstadoEspacio;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.domain.ParqueaderoConfiguracion;
import com.akira.parqueos.parqueadero.domain.TipoSecuencia;
import com.akira.parqueos.parqueadero.repository.EspacioParqueaderoRepository;
import com.akira.parqueos.parqueadero.repository.ParqueaderoConfiguracionRepository;
import com.akira.parqueos.parqueadero.repository.ParqueaderoRepository;
import com.akira.parqueos.parqueadero.repository.SecuenciaRepository;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import com.akira.parqueos.tarifa.calculo.CalculadoraTarifa;
import com.akira.parqueos.tarifa.calculo.ReglasTarifa;
import com.akira.parqueos.tarifa.domain.Redondeo;
import com.akira.parqueos.tarifa.domain.Tarifa;
import com.akira.parqueos.tarifa.domain.TipoRegla;
import com.akira.parqueos.tarifa.repository.TarifaRepository;
import com.akira.parqueos.ticket.domain.EstadoTicket;
import com.akira.parqueos.ticket.domain.Ticket;
import com.akira.parqueos.ticket.dto.TicketDtos.EncabezadoImpresion;
import com.akira.parqueos.ticket.dto.TicketDtos.ImpresionTicketResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.IngresoRequest;
import com.akira.parqueos.ticket.dto.TicketDtos.LiquidacionResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.OcupacionResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.OcupacionTipo;
import com.akira.parqueos.ticket.dto.TicketDtos.TicketResponse;
import com.akira.parqueos.ticket.dto.TicketDtos.TicketResumenResponse;
import com.akira.parqueos.ticket.repository.TicketRepository;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ingreso, consulta, salida y anulación de tickets. Opera siempre sobre el parqueadero
 * seleccionado (encabezado X-Parqueadero-Id) y valida el permiso en ese parqueadero.
 */
@Service
@RequiredArgsConstructor
public class TicketService {

    private static final String ENTIDAD = "tickets";
    /** Estados en los que el vehículo sigue dentro del parqueadero. */
    private static final Set<EstadoTicket> DENTRO = Set.of(EstadoTicket.ACTIVO, EstadoTicket.PAGADO);
    private static final Set<String> ORDENABLES = Set.of("fechaIngreso", "fechaSalida", "numero", "placa", "estado");

    private final TicketRepository repository;
    private final ParqueaderoRepository parqueaderoRepository;
    private final ParqueaderoConfiguracionRepository configuracionRepository;
    private final EspacioParqueaderoRepository espacioRepository;
    private final SecuenciaRepository secuenciaRepository;
    private final TipoVehiculoRepository tipoVehiculoRepository;
    private final TarifaRepository tarifaRepository;
    private final UsuarioRepository usuarioRepository;
    private final LiquidacionService liquidacionService;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    // ------------------------------------------------------------------ ingreso

    @Transactional
    public ImpresionTicketResponse ingresar(IngresoRequest req) {
        Long pid = contexto.parqueaderoActual();
        contexto.requierePermisoEn(pid, Permisos.TICKET_INGRESAR);
        UsuarioAutenticado usuario = contexto.usuario();
        Parqueadero parqueadero = parqueaderoRepository.findById(pid)
                .orElseThrow(() -> new RecursoNoEncontradoException("Parqueadero", pid));
        if (!parqueadero.isActivo()) {
            throw new ReglaNegocioException("PARQUEADERO_INACTIVO", "El parqueadero está inactivo");
        }
        ParqueaderoConfiguracion config = configuracion(parqueadero);
        Instant ahora = Instant.now();
        validarHorario(config, ahora, ZoneId.of(parqueadero.getZonaHoraria()));

        String placa = normalizarPlaca(req.placa());
        TipoVehiculo tipo = tipoVehiculoRepository.findById(req.tipoVehiculoId())
                .filter(TipoVehiculo::isActivo)
                .orElseThrow(() -> new ReglaNegocioException("TIPO_VEHICULO_INVALIDO", "Tipo de vehículo no disponible"));
        if (repository.existsByParqueaderoIdAndPlacaAndEstadoIn(pid, placa, DENTRO)) {
            throw new ConflictoException("La placa " + placa + " ya tiene un ticket activo en este parqueadero");
        }
        Tarifa tarifa = tarifaRepository.findVigente(pid, tipo.getId(), ahora)
                .orElseThrow(() -> new ReglaNegocioException("SIN_TARIFA_VIGENTE",
                        "No hay una tarifa vigente para " + tipo.getNombre() + " en este parqueadero"));

        // Disponibilidad: decremento atómico (no se puede sobrepasar la capacidad con ingresos simultáneos)
        if (parqueaderoRepository.ocuparEspacio(pid) == 0) {
            throw new ReglaNegocioException("SIN_DISPONIBILIDAD", "No hay espacios disponibles en el parqueadero");
        }
        EspacioParqueadero espacio = asignarEspacio(pid, req.espacioId(), tipo);

        Ticket t = new Ticket();
        t.setParqueadero(parqueadero);
        t.setNumero(numero(config, secuenciaRepository.siguiente(pid, TipoSecuencia.TICKET)));
        t.setCodigoQr(UUID.randomUUID());
        t.setPlaca(placa);
        t.setTipoVehiculo(tipo);
        t.setTarifa(tarifa);
        t.setEspacio(espacio);
        t.setEstado(EstadoTicket.ACTIVO);
        t.setFechaIngreso(ahora);
        t.setUsuarioIngreso(usuarioRepository.getReferenceById(usuario.id()));
        t.setObservaciones(vacioANull(req.observaciones()));
        try {
            repository.saveAndFlush(t);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException("La placa " + placa + " o el espacio ya están ocupados por otro ticket");
        }
        liquidacionService.crearSnapshot(t, tarifa);

        auditoria.registrar(OperacionAuditoria.INGRESO_VEHICULO, ENTIDAD, t.getId(), pid, null, resumenAuditoria(t));
        return impresion(t, parqueadero, config, ReglasTarifa.de(tarifa));
    }

    // ------------------------------------------------------------------ consultas

    @Transactional(readOnly = true)
    public PaginaResponse<TicketResumenResponse> listar(Collection<EstadoTicket> estados, String texto, Instant desde,
                                                        Instant hasta, Pageable pageable) {
        Long pid = contexto.parqueaderoActual();
        contexto.requierePermisoEn(pid, Permisos.TICKET_VER);
        Specification<Ticket> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("parqueadero").get("id"), pid));
            if (estados != null && !estados.isEmpty()) {
                p.add(root.get("estado").in(estados));
            }
            if (texto != null && !texto.isBlank()) {
                String patron = "%" + texto.trim().toUpperCase().replace(" ", "") + "%";
                p.add(cb.or(cb.like(root.get("placa"), patron), cb.like(cb.upper(root.get("numero")), patron)));
            }
            if (desde != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("fechaIngreso"), desde));
            }
            if (hasta != null) {
                p.add(cb.lessThan(root.get("fechaIngreso"), hasta));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
        return PaginaResponse.de(repository.findAll(spec, ordenSeguro(pageable)), TicketResumenResponse::de);
    }

    @Transactional(readOnly = true)
    public TicketResponse obtener(Long id) {
        Ticket t = buscar(id, Permisos.TICKET_VER);
        return TicketResponse.de(t);
    }

    /**
     * Busca por código QR (UUID), número de ticket (completo o solo el número) o placa con ticket activo.
     */
    @Transactional(readOnly = true)
    public TicketResponse buscarPorCodigo(String codigo) {
        Long pid = contexto.parqueaderoActual();
        if (!contexto.usuario().tienePermisoEn(pid, Permisos.TICKET_SALIDA)) {
            contexto.requierePermisoEn(pid, Permisos.TICKET_VER);
        }
        String valor = codigo == null ? "" : codigo.trim();
        if (valor.isEmpty()) {
            throw new ReglaNegocioException("CODIGO_REQUERIDO", "Ingrese el número de ticket, la placa o el código QR");
        }
        Optional<Ticket> encontrado = Optional.empty();
        try {
            UUID qr = UUID.fromString(valor);
            encontrado = repository.findByCodigoQr(qr).filter(t -> t.getParqueadero().getId().equals(pid));
        } catch (IllegalArgumentException noEsQr) {
            String mayus = valor.toUpperCase().replace(" ", "");
            encontrado = repository.findByParqueaderoIdAndNumero(pid, mayus);
            if (encontrado.isEmpty() && mayus.matches("\\d{1,9}")) {
                ParqueaderoConfiguracion config = configuracion(parqueaderoRepository.getReferenceById(pid));
                encontrado = repository.findByParqueaderoIdAndNumero(pid, numero(config, Long.parseLong(mayus)));
            }
            if (encontrado.isEmpty()) {
                encontrado = repository.findFirstByParqueaderoIdAndPlacaAndEstadoOrderByFechaIngresoDesc(
                        pid, mayus, EstadoTicket.ACTIVO);
            }
        }
        return encontrado.map(TicketResponse::de)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró un ticket para " + valor));
    }

    @Transactional(readOnly = true)
    public LiquidacionResponse liquidar(Long id, Long descuentoId) {
        Ticket t = buscar(id, Permisos.TICKET_SALIDA);
        if (t.getEstado() != EstadoTicket.ACTIVO) {
            return liquidacionCerrada(t);
        }
        Instant ahora = Instant.now();
        LiquidacionService.Calculo c = liquidacionService.calcular(t, ahora, descuentoId);
        return new LiquidacionResponse(TicketResponse.de(t), ahora, c.liquidacion().minutos(),
                c.liquidacion().enTolerancia(), t.getTarifa().getNombre(), c.liquidacion().lineas(),
                c.liquidacion().subtotal(), c.descuentoAplicado(), c.valorDescuento(), c.total(),
                configuracion(t.getParqueadero()).getMoneda());
    }

    @Transactional
    public ImpresionTicketResponse impresion(Long id, boolean reimpresion) {
        Ticket t = buscar(id, reimpresion ? Permisos.TICKET_REIMPRIMIR : Permisos.TICKET_VER);
        if (reimpresion) {
            auditoria.registrar(OperacionAuditoria.REIMPRESION_TICKET, ENTIDAD, t.getId(), t.getParqueadero().getId(),
                    null, Map.of("numero", t.getNumero()));
        }
        return impresion(t, t.getParqueadero(), configuracion(t.getParqueadero()), liquidacionService.reglas(t.getId()));
    }

    @Transactional(readOnly = true)
    public OcupacionResponse ocupacion() {
        Long pid = contexto.parqueaderoActual();
        contexto.requiereAcceso(pid);
        Parqueadero p = parqueaderoRepository.findById(pid)
                .orElseThrow(() -> new RecursoNoEncontradoException("Parqueadero", pid));
        List<OcupacionTipo> porTipo = repository.contarActivosPorTipo(pid).stream()
                .map(r -> new OcupacionTipo((Long) r[0], (String) r[1], (String) r[2], (Long) r[3])).toList();
        long activos = porTipo.stream().mapToLong(OcupacionTipo::vehiculos).sum();
        return new OcupacionResponse(p.getCapacidadTotal(), p.getEspaciosDisponibles(), p.espaciosOcupados(), activos,
                porTipo);
    }

    // ------------------------------------------------------------------ salida y anulación

    /**
     * Salida sin pago: solo procede si el valor a pagar es cero (p. ej. dentro de la tolerancia).
     * Con valor pendiente se debe registrar el pago desde la caja.
     */
    @Transactional
    public TicketResponse registrarSalida(Long id, String observaciones) {
        Ticket t = buscarParaActualizar(id, Permisos.TICKET_SALIDA);
        validarActivo(t);
        Instant ahora = Instant.now();
        LiquidacionService.Calculo c = liquidacionService.calcular(t, ahora, null);
        if (c.total().signum() > 0) {
            throw new ReglaNegocioException("PAGO_REQUERIDO",
                    "El ticket tiene un valor pendiente de " + c.total() + ": registre el cobro antes de la salida");
        }
        finalizar(t, ahora, c.liquidacion().minutos(), c.liquidacion().subtotal(), BigDecimal.ZERO, BigDecimal.ZERO,
                observaciones);
        auditoria.registrar(OperacionAuditoria.SALIDA_VEHICULO, ENTIDAD, t.getId(), t.getParqueadero().getId(), null,
                resumenAuditoria(t));
        return TicketResponse.de(t);
    }

    /** Procedimiento especial: el vehículo sale sin pagar, con motivo y permiso específico. Queda auditado. */
    @Transactional
    public TicketResponse salidaAutorizada(Long id, String motivo) {
        Ticket t = buscarParaActualizar(id, Permisos.TICKET_SALIDA_ESPECIAL);
        validarActivo(t);
        Instant ahora = Instant.now();
        LiquidacionService.Calculo c = liquidacionService.calcular(t, ahora, null);
        BigDecimal subtotal = c.liquidacion().subtotal();
        finalizar(t, ahora, c.liquidacion().minutos(), subtotal, subtotal, BigDecimal.ZERO,
                "Salida autorizada sin cobro: " + motivo.trim());
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.SALIDA_AUTORIZADA).entidad(ENTIDAD).entidadId(t.getId())
                .parqueaderoId(t.getParqueadero().getId())
                .descripcion("Salida sin cobro de " + t.getPlaca() + " (" + t.getNumero() + "), valor condonado "
                        + subtotal + ". Motivo: " + motivo.trim())
                .despues(resumenAuditoria(t)).build());
        return TicketResponse.de(t);
    }

    @Transactional
    public TicketResponse anular(Long id, String motivo) {
        Ticket t = buscarParaActualizar(id, Permisos.TICKET_ANULAR);
        validarActivo(t);
        Map<String, Object> antes = resumenAuditoria(t);
        Instant ahora = Instant.now();
        t.setEstado(EstadoTicket.ANULADO);
        t.setAnuladoPor(usuarioRepository.getReferenceById(contexto.usuario().id()));
        t.setAnuladoEn(ahora);
        t.setMotivoAnulacion(motivo.trim());
        t.setFechaSalida(ahora);
        liberar(t);
        repository.flush();
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.ANULACION_TICKET).entidad(ENTIDAD).entidadId(t.getId())
                .parqueaderoId(t.getParqueadero().getId())
                .descripcion("Anulación del ticket " + t.getNumero() + ": " + motivo.trim())
                .antes(antes).despues(resumenAuditoria(t)).build());
        return TicketResponse.de(t);
    }

    /**
     * Cierra el ticket: registra la salida, los valores y libera el espacio.
     * Lo usa también el registro de pagos.
     */
    public void finalizar(Ticket t, Instant salida, long minutos, BigDecimal calculado, BigDecimal descuento,
                          BigDecimal total, String observaciones) {
        t.setEstado(EstadoTicket.FINALIZADO);
        t.setFechaSalida(salida);
        t.setMinutosPermanencia((int) Math.min(Integer.MAX_VALUE, minutos));
        t.setValorCalculado(calculado);
        t.setValorDescuento(descuento);
        t.setValorTotal(total);
        t.setUsuarioSalida(usuarioRepository.getReferenceById(contexto.usuario().id()));
        String obs = vacioANull(observaciones);
        if (obs != null) {
            String previas = t.getObservaciones();
            String unidas = previas == null ? obs : previas + " | " + obs;
            t.setObservaciones(unidas.length() > 500 ? unidas.substring(0, 500) : unidas);
        }
        liberar(t);
        repository.flush();
    }

    // ------------------------------------------------------------------ auxiliares

    private void liberar(Ticket t) {
        parqueaderoRepository.liberarEspacio(t.getParqueadero().getId());
        EspacioParqueadero e = t.getEspacio();
        if (e != null && e.getEstado() == EstadoEspacio.OCUPADO) {
            e.setEstado(EstadoEspacio.LIBRE);
        }
    }

    private Ticket buscar(Long id, String permiso) {
        Ticket t = repository.findDetalleById(id).orElseThrow(() -> new RecursoNoEncontradoException("Ticket", id));
        contexto.requierePermisoEn(t.getParqueadero().getId(), permiso);
        return t;
    }

    private Ticket buscarParaActualizar(Long id, String permiso) {
        Ticket t = buscar(id, permiso);
        Long actual = contexto.usuario().parqueaderoActual();
        if (actual != null && !actual.equals(t.getParqueadero().getId())) {
            throw new ReglaNegocioException("OTRO_PARQUEADERO", "El ticket pertenece a otro parqueadero");
        }
        return t;
    }

    private static void validarActivo(Ticket t) {
        if (t.getEstado() != EstadoTicket.ACTIVO) {
            throw new ReglaNegocioException("TICKET_NO_ACTIVO",
                    "El ticket " + t.getNumero() + " está " + t.getEstado().name().toLowerCase());
        }
    }

    private EspacioParqueadero asignarEspacio(Long pid, Long espacioId, TipoVehiculo tipo) {
        if (espacioId != null) {
            EspacioParqueadero e = espacioRepository.findByIdAndParqueaderoId(espacioId, pid)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Espacio", espacioId));
            if (!e.isActivo() || e.getEstado() != EstadoEspacio.LIBRE) {
                throw new ReglaNegocioException("ESPACIO_NO_DISPONIBLE", "El espacio " + e.getCodigo() + " no está libre");
            }
            if (e.getTipoVehiculo() != null && !e.getTipoVehiculo().getId().equals(tipo.getId())) {
                throw new ReglaNegocioException("ESPACIO_INCOMPATIBLE",
                        "El espacio " + e.getCodigo() + " es para " + e.getTipoVehiculo().getNombre());
            }
            e.setEstado(EstadoEspacio.OCUPADO);
            return e;
        }
        // Asignación automática: primero los espacios exclusivos del tipo, luego los de uso general
        Optional<EspacioParqueadero> libre = espacioRepository.findByParqueaderoIdOrderByCodigoAsc(pid).stream()
                .filter(e -> e.isActivo() && e.getEstado() == EstadoEspacio.LIBRE)
                .filter(e -> e.getTipoVehiculo() == null || e.getTipoVehiculo().getId().equals(tipo.getId()))
                .min(Comparator.comparing((EspacioParqueadero e) -> e.getTipoVehiculo() == null ? 1 : 0));
        libre.ifPresent(e -> e.setEstado(EstadoEspacio.OCUPADO));
        return libre.orElse(null);
    }

    private static void validarHorario(ParqueaderoConfiguracion c, Instant ahora, ZoneId zona) {
        if (c.isAbierto24h() || c.getHoraApertura() == null || c.getHoraCierre() == null) {
            return;
        }
        LocalTime hora = ahora.atZone(zona).toLocalTime();
        LocalTime abre = c.getHoraApertura();
        LocalTime cierra = c.getHoraCierre();
        boolean abierto = abre.isBefore(cierra)
                ? !hora.isBefore(abre) && hora.isBefore(cierra)
                : !hora.isBefore(abre) || hora.isBefore(cierra);
        if (!abierto) {
            throw new ReglaNegocioException("FUERA_DE_HORARIO",
                    "El parqueadero atiende de " + abre + " a " + cierra);
        }
    }

    private ParqueaderoConfiguracion configuracion(Parqueadero p) {
        return configuracionRepository.findById(p.getId()).orElseGet(ParqueaderoConfiguracion::new);
    }

    static String numero(ParqueaderoConfiguracion c, long secuencia) {
        return c.getPrefijoTicket() + "-" + String.format("%06d", secuencia);
    }

    static String normalizarPlaca(String placa) {
        String p = placa == null ? "" : placa.trim().toUpperCase().replaceAll("\\s+", "");
        if (!p.matches("^[A-Z0-9-]{3,15}$")) {
            throw new ReglaNegocioException("PLACA_INVALIDA", "La placa solo admite letras, números y guion (3 a 15)");
        }
        return p;
    }

    private static Pageable ordenSeguro(Pageable pageable) {
        Sort orden = Sort.by(pageable.getSort().stream().filter(o -> ORDENABLES.contains(o.getProperty())).toList());
        if (orden.isUnsorted()) {
            orden = Sort.by(Sort.Direction.DESC, "fechaIngreso");
        }
        return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), orden);
    }

    private LiquidacionResponse liquidacionCerrada(Ticket t) {
        BigDecimal calculado = t.getValorCalculado() == null ? BigDecimal.ZERO : t.getValorCalculado();
        BigDecimal total = t.getValorTotal() == null ? BigDecimal.ZERO : t.getValorTotal();
        return new LiquidacionResponse(TicketResponse.de(t), t.getFechaSalida(),
                t.getMinutosPermanencia() == null ? 0 : t.getMinutosPermanencia(), false, t.getTarifa().getNombre(),
                List.of(), calculado, null, t.getValorDescuento(), total, configuracion(t.getParqueadero()).getMoneda());
    }

    private ImpresionTicketResponse impresion(Ticket t, Parqueadero p, ParqueaderoConfiguracion c, ReglasTarifa reglas) {
        return new ImpresionTicketResponse(TicketResponse.de(t), encabezado(p, c), describirTarifa(reglas));
    }

    /** Datos del parqueadero para documentos impresos (tickets, comprobantes, cierres de caja). */
    public EncabezadoImpresion encabezado(Parqueadero p) {
        return encabezado(p, configuracion(p));
    }

    private static EncabezadoImpresion encabezado(Parqueadero p, ParqueaderoConfiguracion c) {
        return new EncabezadoImpresion(p.getNombreComercial(), p.getRuc(), p.getDireccion(), p.getTelefono(),
                p.getLogoUrl(), p.getZonaHoraria(), c.getMoneda(), c.getTicketAnchoMm(), c.isTicketMostrarLogo(),
                c.isTicketMostrarQr(), c.isTicketMostrarBarras(), c.getTicketMensaje(), c.getTicketPie());
    }

    /** Siguiente número de comprobante de pago del parqueadero (p. ej. C-000001). */
    public String siguienteComprobante(Parqueadero p) {
        return configuracion(p).getPrefijoComprobante() + "-"
                + String.format("%06d", secuenciaRepository.siguiente(p.getId(), TipoSecuencia.COMPROBANTE));
    }

    /** Resumen legible de la tarifa para el ticket impreso. */
    static List<String> describirTarifa(ReglasTarifa r) {
        List<String> lineas = new ArrayList<>();
        for (ReglasTarifa.Regla d : r.reglas()) {
            String cada = CalculadoraTarifa.describirMinutos(d.unidadMinutos());
            String valor = "$" + d.valorUnidad().setScale(2);
            String fraccion = d.redondeo() == Redondeo.ARRIBA ? " o fracción" : "";
            String texto = switch (d.tipoRegla()) {
                case TRAMO -> (d.minutosDesde() == 0 && d.minutosHasta() == null ? "" :
                        d.minutosHasta() == null ? "Después de " + duracion(d.minutosDesde()) + ": "
                                : d.minutosDesde() == 0 ? "Hasta " + duracion(d.minutosHasta()) + ": "
                                : "De " + duracion(d.minutosDesde()) + " a " + duracion(d.minutosHasta()) + ": ")
                        + valor + " por " + cada + fraccion;
                case DIARIA -> valor + " por " + cada;
                case NOCTURNA -> "Nocturna " + d.horaInicio() + "-" + d.horaFin() + ": " + valor + " por " + cada;
                case ESPECIAL -> (d.descripcion() != null ? d.descripcion() : "Especial") + ": " + valor + " por " + cada;
            };
            lineas.add(d.tipoRegla() == TipoRegla.TRAMO && d.descripcion() != null ? d.descripcion() + ": " + valor
                    + " por " + cada : texto);
        }
        if (r.toleranciaMinutos() > 0) {
            lineas.add("Tolerancia gratuita: " + r.toleranciaMinutos() + " min");
        }
        if (r.valorMinimo().signum() > 0) {
            lineas.add("Tarifa mínima: $" + r.valorMinimo().setScale(2));
        }
        if (r.topeDiario() != null) {
            lineas.add("Máximo por 24 h: $" + r.topeDiario().setScale(2));
        }
        return lineas;
    }

    /** 60 -> "1 h", 90 -> "1 h 30 min", 45 -> "45 min". */
    static String duracion(int minutos) {
        int h = minutos / 60;
        int m = minutos % 60;
        return h == 0 ? m + " min" : m == 0 ? h + " h" : h + " h " + m + " min";
    }

    private static Map<String, Object> resumenAuditoria(Ticket t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("numero", t.getNumero());
        m.put("placa", t.getPlaca());
        m.put("estado", t.getEstado());
        m.put("tipoVehiculo", t.getTipoVehiculo().getCodigo());
        m.put("tarifaId", t.getTarifa().getId());
        m.put("espacio", t.getEspacio() == null ? null : t.getEspacio().getCodigo());
        m.put("fechaIngreso", t.getFechaIngreso());
        m.put("fechaSalida", t.getFechaSalida());
        m.put("valorCalculado", t.getValorCalculado());
        m.put("valorDescuento", t.getValorDescuento());
        m.put("valorTotal", t.getValorTotal());
        return m;
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
