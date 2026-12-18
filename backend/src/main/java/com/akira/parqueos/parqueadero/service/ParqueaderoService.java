package com.akira.parqueos.parqueadero.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.empresa.domain.Empresa;
import com.akira.parqueos.empresa.repository.EmpresaRepository;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.domain.ParqueaderoConfiguracion;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ConfiguracionParqueaderoRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ConfiguracionParqueaderoResponse;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ParqueaderoRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.ParqueaderoResponse;
import com.akira.parqueos.parqueadero.repository.ParqueaderoConfiguracionRepository;
import com.akira.parqueos.parqueadero.repository.ParqueaderoRepository;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ParqueaderoService {

    private static final String ENTIDAD = "parqueaderos";

    private final ParqueaderoRepository repository;
    private final ParqueaderoConfiguracionRepository configuracionRepository;
    private final EmpresaRepository empresaRepository;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    /** Parqueaderos a los que el usuario tiene acceso. */
    @Transactional(readOnly = true)
    public List<ParqueaderoResponse> listar() {
        UsuarioAutenticado u = contexto.usuario();
        List<Parqueadero> lista = u.tieneAccesoGlobal()
                ? repository.findAllByOrderByNombreComercialAsc()
                : repository.findByIdInOrderByNombreComercialAsc(u.permisosPorParqueadero().keySet());
        return lista.stream().map(ParqueaderoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public ParqueaderoResponse obtener(Long id) {
        contexto.requiereAcceso(id);
        return ParqueaderoResponse.de(buscar(id));
    }

    /** Crear parqueaderos es una operación global (SUPER_ADMIN). */
    @Transactional
    public ParqueaderoResponse crear(ParqueaderoRequest req) {
        contexto.requierePermisoGlobal(Permisos.PARQUEADERO_GESTIONAR);
        Empresa empresa = empresaRepository.findById(req.empresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa", req.empresaId()));
        if (!empresa.isActivo()) {
            throw new ReglaNegocioException("EMPRESA_INACTIVA", "La empresa está inactiva");
        }
        if (repository.existsByEmpresaIdAndCodigo(empresa.getId(), req.codigo())) {
            throw new ConflictoException("Ya existe un parqueadero con el código " + req.codigo());
        }
        Parqueadero p = new Parqueadero();
        p.setEmpresa(empresa);
        aplicar(p, req);
        p.setCapacidadTotal(req.capacidadTotal());
        p.setEspaciosDisponibles(req.capacidadTotal());
        repository.save(p);

        ParqueaderoConfiguracion conf = new ParqueaderoConfiguracion();
        conf.setParqueadero(p);
        conf.setAbierto24h(true);
        configuracionRepository.save(conf);

        ParqueaderoResponse r = ParqueaderoResponse.de(p);
        auditoria.registrar(OperacionAuditoria.CREAR, ENTIDAD, p.getId(), p.getId(), null, r);
        return r;
    }

    /**
     * Actualiza los datos del parqueadero. La capacidad no puede quedar por debajo de los
     * vehículos que están dentro; los espacios disponibles se recalculan con bloqueo.
     */
    @Transactional
    public ParqueaderoResponse actualizar(Long id, ParqueaderoRequest req) {
        contexto.requierePermisoEn(id, Permisos.PARQUEADERO_GESTIONAR);
        Parqueadero p = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Parqueadero", id));
        if (!p.getEmpresa().getId().equals(req.empresaId())) {
            throw new ReglaNegocioException("EMPRESA_NO_MODIFICABLE", "No se puede cambiar la empresa del parqueadero");
        }
        if (repository.existsByEmpresaIdAndCodigoAndIdNot(req.empresaId(), req.codigo(), id)) {
            throw new ConflictoException("Ya existe un parqueadero con el código " + req.codigo());
        }
        ParqueaderoResponse antes = ParqueaderoResponse.de(p);
        int ocupados = p.espaciosOcupados();
        if (req.capacidadTotal() < ocupados) {
            throw new ReglaNegocioException("CAPACIDAD_INSUFICIENTE",
                    "La capacidad no puede ser menor a los " + ocupados + " vehículos estacionados");
        }
        aplicar(p, req);
        p.setCapacidadTotal(req.capacidadTotal());
        p.setEspaciosDisponibles(req.capacidadTotal() - ocupados);
        repository.flush();
        ParqueaderoResponse despues = ParqueaderoResponse.de(p);
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, ENTIDAD, id, id, antes, despues);
        return despues;
    }

    @Transactional
    public ParqueaderoResponse cambiarEstado(Long id, boolean activo) {
        contexto.requierePermisoGlobal(Permisos.PARQUEADERO_GESTIONAR);
        Parqueadero p = buscar(id);
        p.setActivo(activo);
        auditoria.registrar(activo ? OperacionAuditoria.ACTIVAR : OperacionAuditoria.DESACTIVAR, ENTIDAD, id, id,
                null, null);
        return ParqueaderoResponse.de(p);
    }

    @Transactional(readOnly = true)
    public ConfiguracionParqueaderoResponse obtenerConfiguracion(Long id) {
        contexto.requiereAcceso(id);
        return ConfiguracionParqueaderoResponse.de(buscarConfiguracion(id));
    }

    @Transactional
    public ConfiguracionParqueaderoResponse actualizarConfiguracion(Long id, ConfiguracionParqueaderoRequest req) {
        contexto.requierePermisoEn(id, Permisos.PARQUEADERO_GESTIONAR);
        ParqueaderoConfiguracion c = buscarConfiguracion(id);
        ConfiguracionParqueaderoResponse antes = ConfiguracionParqueaderoResponse.de(c);
        c.setAbierto24h(req.abierto24h());
        c.setHoraApertura(req.abierto24h() ? null : req.horaApertura());
        c.setHoraCierre(req.abierto24h() ? null : req.horaCierre());
        c.setToleranciaSalidaMin(req.toleranciaSalidaMin());
        c.setPrefijoTicket(req.prefijoTicket());
        c.setPrefijoComprobante(req.prefijoComprobante());
        c.setMoneda(req.moneda());
        c.setTicketAnchoMm(req.ticketAnchoMm());
        c.setTicketMostrarLogo(req.ticketMostrarLogo());
        c.setTicketMostrarQr(req.ticketMostrarQr());
        c.setTicketMostrarBarras(req.ticketMostrarBarras());
        c.setTicketMensaje(req.ticketMensaje());
        c.setTicketPie(req.ticketPie());
        configuracionRepository.flush();
        ConfiguracionParqueaderoResponse despues = ConfiguracionParqueaderoResponse.de(c);
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "parqueaderos_configuracion", id, id, antes, despues);
        return despues;
    }

    public Parqueadero buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Parqueadero", id));
    }

    private ParqueaderoConfiguracion buscarConfiguracion(Long id) {
        return configuracionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Configuración del parqueadero", id));
    }

    private static void aplicar(Parqueadero p, ParqueaderoRequest req) {
        p.setCodigo(req.codigo());
        p.setNombreComercial(req.nombreComercial().trim());
        p.setRuc(req.ruc());
        p.setDireccion(req.direccion().trim());
        p.setTelefono(req.telefono());
        p.setEmail(req.email());
        p.setLogoUrl(req.logoUrl());
        if (req.zonaHoraria() != null && !req.zonaHoraria().isBlank()) {
            p.setZonaHoraria(req.zonaHoraria());
        }
    }
}
