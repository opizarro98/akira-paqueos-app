package com.akira.parqueos.tarifa.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import com.akira.parqueos.catalogo.repository.TipoVehiculoRepository;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.service.ParqueaderoService;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.tarifa.domain.Redondeo;
import com.akira.parqueos.tarifa.domain.Tarifa;
import com.akira.parqueos.tarifa.domain.TarifaDetalle;
import com.akira.parqueos.tarifa.domain.TipoRegla;
import com.akira.parqueos.tarifa.dto.TarifaDtos.DetalleRequest;
import com.akira.parqueos.tarifa.dto.TarifaDtos.TarifaRequest;
import com.akira.parqueos.tarifa.dto.TarifaDtos.TarifaResponse;
import com.akira.parqueos.tarifa.dto.TarifaDtos.TarifaResumenResponse;
import com.akira.parqueos.tarifa.repository.TarifaRepository;
import com.akira.parqueos.ticket.repository.TicketRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tarifas por parqueadero y tipo de vehículo, con vigencia.
 * - Al crear una tarifa nueva se cierra automáticamente la tarifa abierta anterior.
 * - Una tarifa ya usada por tickets no cambia sus reglas: se crea una nueva versión.
 * - Los tickets guardan su propia copia (snapshot), así que nunca se ven afectados.
 */
@Service
@RequiredArgsConstructor
public class TarifaService {

    private static final String ENTIDAD = "tarifas";

    private final TarifaRepository repository;
    private final TipoVehiculoRepository tipoVehiculoRepository;
    private final TicketRepository ticketRepository;
    private final ParqueaderoService parqueaderoService;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public List<TarifaResumenResponse> listar(Long parqueaderoId) {
        contexto.requierePermisoEn(parqueaderoId, Permisos.TARIFA_VER);
        return repository.findByParqueaderoIdOrderByTipoVehiculoOrdenAscVigenteDesdeDesc(parqueaderoId).stream()
                .map(TarifaResumenResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public TarifaResponse obtener(Long id) {
        Tarifa t = buscar(id);
        contexto.requierePermisoEn(t.getParqueadero().getId(), Permisos.TARIFA_VER);
        return TarifaResponse.de(t, ticketRepository.existsByTarifaId(id));
    }

    @Transactional(readOnly = true)
    public TarifaResponse vigente(Long parqueaderoId, Long tipoVehiculoId) {
        contexto.requierePermisoEn(parqueaderoId, Permisos.TARIFA_VER);
        Tarifa t = repository.findVigente(parqueaderoId, tipoVehiculoId, Instant.now())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No hay tarifa vigente para el tipo de vehículo indicado"));
        return TarifaResponse.de(t, ticketRepository.existsByTarifaId(t.getId()));
    }

    @Transactional
    public TarifaResponse crear(TarifaRequest req) {
        contexto.requierePermisoEn(req.parqueaderoId(), Permisos.TARIFA_GESTIONAR);
        Parqueadero p = parqueaderoService.buscar(req.parqueaderoId());
        TipoVehiculo tipo = tipoVehiculoRepository.findById(req.tipoVehiculoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Tipo de vehículo", req.tipoVehiculoId()));
        Instant desde = req.vigenteDesde() == null ? Instant.now().truncatedTo(ChronoUnit.SECONDS) : req.vigenteDesde();
        validarVigencia(desde, req.vigenteHasta());
        List<TarifaDetalle> detalles = construirDetalles(req.detalles());

        // Cierra la tarifa abierta anterior para que la nueva tome su lugar desde "desde"
        repository.findAbiertasAntesDe(p.getId(), tipo.getId(), desde).forEach(anterior -> {
            anterior.setVigenteHasta(desde);
            auditoria.registrar(OperacionAuditoria.CAMBIO_TARIFA, ENTIDAD, anterior.getId(), p.getId(),
                    null, "Vigencia cerrada por nueva tarifa");
        });
        // Hibernate ejecuta INSERT antes que UPDATE: se fuerza el cierre antes de insertar la nueva
        repository.flush();

        Tarifa t = new Tarifa();
        t.setParqueadero(p);
        t.setTipoVehiculo(tipo);
        aplicarCabecera(t, req);
        t.setVigenteDesde(desde);
        t.setVigenteHasta(req.vigenteHasta());
        t.reemplazarDetalles(detalles);
        guardar(t);

        TarifaResponse r = TarifaResponse.de(t, false);
        auditoria.registrar(OperacionAuditoria.CAMBIO_TARIFA, ENTIDAD, t.getId(), p.getId(), null, r);
        return r;
    }

    @Transactional
    public TarifaResponse actualizar(Long id, TarifaRequest req) {
        Tarifa t = buscar(id);
        Long pid = t.getParqueadero().getId();
        contexto.requierePermisoEn(pid, Permisos.TARIFA_GESTIONAR);
        if (!pid.equals(req.parqueaderoId()) || !t.getTipoVehiculo().getId().equals(req.tipoVehiculoId())) {
            throw new ReglaNegocioException("TARIFA_NO_MODIFICABLE",
                    "No se puede cambiar el parqueadero ni el tipo de vehículo de una tarifa");
        }
        boolean enUso = ticketRepository.existsByTarifaId(id);
        TarifaResponse antes = TarifaResponse.de(t, enUso);
        Instant desde = req.vigenteDesde() == null ? t.getVigenteDesde() : req.vigenteDesde();
        validarVigencia(desde, req.vigenteHasta());

        if (enUso) {
            // Solo datos descriptivos y fin de vigencia; las reglas quedan congeladas
            boolean cambiaReglas = !Objects.equals(t.getToleranciaMinutos(), req.toleranciaMinutos())
                    || t.getValorMinimo().compareTo(req.valorMinimo()) != 0
                    || !mismoValor(t.getTopeDiario(), req.topeDiario())
                    || !t.getVigenteDesde().equals(desde)
                    || !mismosDetalles(t.getDetalles(), construirDetalles(req.detalles()));
            if (cambiaReglas) {
                throw new ReglaNegocioException("TARIFA_EN_USO",
                        "La tarifa ya fue aplicada a tickets. Cree una nueva tarifa para cambiar sus reglas");
            }
            t.setNombre(req.nombre().trim());
            t.setDescripcion(req.descripcion());
            t.setVigenteHasta(req.vigenteHasta());
        } else {
            aplicarCabecera(t, req);
            t.setVigenteDesde(desde);
            t.setVigenteHasta(req.vigenteHasta());
            t.reemplazarDetalles(construirDetalles(req.detalles()));
        }
        guardar(t);
        TarifaResponse despues = TarifaResponse.de(t, enUso);
        auditoria.registrar(OperacionAuditoria.CAMBIO_TARIFA, ENTIDAD, id, pid, antes, despues);
        return despues;
    }

    @Transactional
    public TarifaResponse cambiarEstado(Long id, boolean activo) {
        Tarifa t = buscar(id);
        Long pid = t.getParqueadero().getId();
        contexto.requierePermisoEn(pid, Permisos.TARIFA_GESTIONAR);
        t.setActivo(activo);
        guardar(t);
        auditoria.registrar(OperacionAuditoria.CAMBIO_TARIFA, ENTIDAD, id, pid, null,
                activo ? "Tarifa activada" : "Tarifa desactivada");
        return TarifaResponse.de(t, ticketRepository.existsByTarifaId(id));
    }

    private void guardar(Tarifa t) {
        try {
            repository.saveAndFlush(t);
        } catch (DataIntegrityViolationException e) {
            if (e.getMostSpecificCause().getMessage().contains("ex_tarifas_vigencia")) {
                throw new ConflictoException("La vigencia se superpone con otra tarifa activa del mismo tipo de vehículo");
            }
            throw e;
        }
    }

    private Tarifa buscar(Long id) {
        return repository.findWithDetallesById(id).orElseThrow(() -> new RecursoNoEncontradoException("Tarifa", id));
    }

    private static void aplicarCabecera(Tarifa t, TarifaRequest req) {
        t.setNombre(req.nombre().trim());
        t.setDescripcion(req.descripcion());
        t.setToleranciaMinutos(req.toleranciaMinutos());
        t.setValorMinimo(req.valorMinimo());
        t.setTopeDiario(req.topeDiario());
    }

    private static void validarVigencia(Instant desde, Instant hasta) {
        if (hasta != null && !hasta.isAfter(desde)) {
            throw new ReglaNegocioException("VIGENCIA_INVALIDA", "La fecha de fin debe ser posterior a la de inicio");
        }
    }

    /**
     * Reglas de consistencia: debe existir al menos un TRAMO o una regla DIARIA; los tramos
     * empiezan en el minuto 0, son contiguos y solo el último puede quedar abierto.
     */
    static List<TarifaDetalle> construirDetalles(List<DetalleRequest> reqs) {
        List<DetalleRequest> tramos = reqs.stream()
                .filter(d -> d.tipoRegla() == TipoRegla.TRAMO)
                .sorted(Comparator.comparingInt(DetalleRequest::minutosDesde))
                .toList();
        boolean hayDiaria = reqs.stream().anyMatch(d -> d.tipoRegla() == TipoRegla.DIARIA);
        if (tramos.isEmpty() && !hayDiaria) {
            throw new ReglaNegocioException("TARIFA_SIN_TRAMOS", "Defina al menos un tramo o una tarifa diaria");
        }
        int esperado = 0;
        for (int i = 0; i < tramos.size(); i++) {
            DetalleRequest d = tramos.get(i);
            if (d.minutosDesde() != esperado) {
                throw new ReglaNegocioException("TRAMOS_NO_CONTIGUOS", "Los tramos deben empezar en el minuto 0 y ser"
                        + " contiguos (se esperaba un tramo desde el minuto " + esperado + ")");
            }
            boolean ultimo = i == tramos.size() - 1;
            if (d.minutosHasta() == null && !ultimo) {
                throw new ReglaNegocioException("TRAMO_ABIERTO", "Solo el último tramo puede no tener fin");
            }
            if (d.minutosHasta() != null && d.minutosHasta() <= d.minutosDesde()) {
                throw new ReglaNegocioException("TRAMO_INVALIDO", "El fin de un tramo debe ser mayor que su inicio");
            }
            esperado = d.minutosHasta() == null ? Integer.MAX_VALUE : d.minutosHasta();
        }
        for (DetalleRequest d : reqs) {
            if ((d.tipoRegla() == TipoRegla.NOCTURNA || d.tipoRegla() == TipoRegla.ESPECIAL)
                    && (d.horaInicio() == null || d.horaFin() == null)) {
                throw new ReglaNegocioException("HORARIO_REQUERIDO",
                        "Las reglas " + d.tipoRegla() + " requieren hora de inicio y fin");
            }
        }
        return reqs.stream().map(d -> {
            TarifaDetalle td = new TarifaDetalle();
            td.setTipoRegla(d.tipoRegla());
            td.setOrden(d.orden());
            td.setMinutosDesde(d.minutosDesde());
            td.setMinutosHasta(d.minutosHasta());
            td.setUnidadMinutos(d.unidadMinutos());
            td.setValorUnidad(d.valorUnidad());
            td.setRedondeo(d.redondeo() == null ? Redondeo.ARRIBA : d.redondeo());
            td.setHoraInicio(d.horaInicio());
            td.setHoraFin(d.horaFin());
            td.setDiasSemana(d.diasSemana());
            td.setDescripcion(d.descripcion());
            return td;
        }).toList();
    }

    private static boolean mismosDetalles(List<TarifaDetalle> a, List<TarifaDetalle> b) {
        if (a.size() != b.size()) {
            return false;
        }
        Comparator<TarifaDetalle> orden = Comparator.comparing(TarifaDetalle::getTipoRegla)
                .thenComparingInt(TarifaDetalle::getMinutosDesde);
        List<TarifaDetalle> x = a.stream().sorted(orden).toList();
        List<TarifaDetalle> y = b.stream().sorted(orden).toList();
        for (int i = 0; i < x.size(); i++) {
            TarifaDetalle d1 = x.get(i);
            TarifaDetalle d2 = y.get(i);
            if (d1.getTipoRegla() != d2.getTipoRegla() || d1.getMinutosDesde() != d2.getMinutosDesde()
                    || !Objects.equals(d1.getMinutosHasta(), d2.getMinutosHasta())
                    || d1.getUnidadMinutos() != d2.getUnidadMinutos()
                    || d1.getValorUnidad().compareTo(d2.getValorUnidad()) != 0
                    || d1.getRedondeo() != d2.getRedondeo()
                    || !Objects.equals(d1.getHoraInicio(), d2.getHoraInicio())
                    || !Objects.equals(d1.getHoraFin(), d2.getHoraFin())
                    || !Objects.equals(d1.getDiasSemana(), d2.getDiasSemana())) {
                return false;
            }
        }
        return true;
    }

    private static boolean mismoValor(java.math.BigDecimal a, java.math.BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }
}
