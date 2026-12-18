package com.akira.parqueos.parqueadero.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import com.akira.parqueos.catalogo.repository.TipoVehiculoRepository;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.parqueadero.domain.EspacioParqueadero;
import com.akira.parqueos.parqueadero.domain.EstadoEspacio;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.EspacioRequest;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.EspacioResponse;
import com.akira.parqueos.parqueadero.dto.ParqueaderoDtos.GenerarEspaciosRequest;
import com.akira.parqueos.parqueadero.repository.EspacioParqueaderoRepository;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Espacios individuales (opcionales): permiten asignar un puesto concreto a cada ticket. */
@Service
@RequiredArgsConstructor
public class EspacioService {

    private final EspacioParqueaderoRepository repository;
    private final TipoVehiculoRepository tipoVehiculoRepository;
    private final ParqueaderoService parqueaderoService;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public List<EspacioResponse> listar(Long parqueaderoId) {
        contexto.requiereAcceso(parqueaderoId);
        return repository.findByParqueaderoIdOrderByCodigoAsc(parqueaderoId).stream()
                .map(EspacioResponse::de).toList();
    }

    @Transactional
    public EspacioResponse crear(Long parqueaderoId, EspacioRequest req) {
        contexto.requierePermisoEn(parqueaderoId, Permisos.ESPACIO_GESTIONAR);
        Parqueadero p = parqueaderoService.buscar(parqueaderoId);
        if (repository.existsByParqueaderoIdAndCodigo(parqueaderoId, req.codigo())) {
            throw new ConflictoException("Ya existe el espacio " + req.codigo());
        }
        validarCapacidad(p, 1);
        EspacioParqueadero e = nuevo(p, req.codigo(), tipo(req.tipoVehiculoId()), req.nivel());
        repository.save(e);
        auditoria.registrar(OperacionAuditoria.CREAR, "espacios_parqueadero", e.getId(), parqueaderoId, null,
                EspacioResponse.de(e));
        return EspacioResponse.de(e);
    }

    /** Genera espacios consecutivos: prefijo + número (ej. A-001 ... A-050). */
    @Transactional
    public List<EspacioResponse> generar(Long parqueaderoId, GenerarEspaciosRequest req) {
        contexto.requierePermisoEn(parqueaderoId, Permisos.ESPACIO_GESTIONAR);
        Parqueadero p = parqueaderoService.buscar(parqueaderoId);
        validarCapacidad(p, req.cantidad());
        TipoVehiculo tipo = tipo(req.tipoVehiculoId());
        int inicio = req.numeroInicial() == null ? 1 : req.numeroInicial();
        int digitos = Math.max(3, String.valueOf(inicio + req.cantidad() - 1).length());
        List<EspacioParqueadero> nuevos = new ArrayList<>();
        for (int i = 0; i < req.cantidad(); i++) {
            String codigo = req.prefijo() + String.format("%0" + digitos + "d", inicio + i);
            if (repository.existsByParqueaderoIdAndCodigo(parqueaderoId, codigo)) {
                throw new ConflictoException("Ya existe el espacio " + codigo);
            }
            nuevos.add(nuevo(p, codigo, tipo, req.nivel()));
        }
        repository.saveAll(nuevos);
        auditoria.registrar(OperacionAuditoria.CREAR, "espacios_parqueadero", null, parqueaderoId, null,
                Map.of("cantidad", req.cantidad(), "prefijo", req.prefijo()));
        return nuevos.stream().map(EspacioResponse::de).toList();
    }

    @Transactional
    public EspacioResponse actualizar(Long parqueaderoId, Long id, EspacioRequest req) {
        contexto.requierePermisoEn(parqueaderoId, Permisos.ESPACIO_GESTIONAR);
        EspacioParqueadero e = buscar(parqueaderoId, id);
        if (!e.getCodigo().equals(req.codigo()) && repository.existsByParqueaderoIdAndCodigo(parqueaderoId, req.codigo())) {
            throw new ConflictoException("Ya existe el espacio " + req.codigo());
        }
        EspacioResponse antes = EspacioResponse.de(e);
        e.setCodigo(req.codigo());
        e.setTipoVehiculo(tipo(req.tipoVehiculoId()));
        e.setNivel(req.nivel());
        repository.flush();
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "espacios_parqueadero", id, parqueaderoId, antes,
                EspacioResponse.de(e));
        return EspacioResponse.de(e);
    }

    /** Cambio manual de estado: solo entre LIBRE, RESERVADO e INHABILITADO (OCUPADO lo gestionan los tickets). */
    @Transactional
    public EspacioResponse cambiarEstado(Long parqueaderoId, Long id, EstadoEspacio estado) {
        contexto.requierePermisoEn(parqueaderoId, Permisos.ESPACIO_GESTIONAR);
        EspacioParqueadero e = buscar(parqueaderoId, id);
        if (estado == EstadoEspacio.OCUPADO || e.getEstado() == EstadoEspacio.OCUPADO) {
            throw new ReglaNegocioException("ESPACIO_OCUPADO",
                    "El estado OCUPADO solo cambia con el ingreso y la salida de vehículos");
        }
        EstadoEspacio anterior = e.getEstado();
        e.setEstado(estado);
        e.setActivo(estado != EstadoEspacio.INHABILITADO);
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "espacios_parqueadero", id, parqueaderoId,
                Map.of("estado", anterior), Map.of("estado", estado));
        return EspacioResponse.de(e);
    }

    private EspacioParqueadero buscar(Long parqueaderoId, Long id) {
        return repository.findByIdAndParqueaderoId(id, parqueaderoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Espacio", id));
    }

    private void validarCapacidad(Parqueadero p, int nuevos) {
        long actuales = repository.countByParqueaderoIdAndActivoTrue(p.getId());
        if (actuales + nuevos > p.getCapacidadTotal()) {
            throw new ReglaNegocioException("CAPACIDAD_EXCEDIDA", "La cantidad de espacios (" + (actuales + nuevos)
                    + ") supera la capacidad del parqueadero (" + p.getCapacidadTotal() + ")");
        }
    }

    private TipoVehiculo tipo(Long id) {
        return id == null ? null : tipoVehiculoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tipo de vehículo", id));
    }

    private static EspacioParqueadero nuevo(Parqueadero p, String codigo, TipoVehiculo tipo, String nivel) {
        EspacioParqueadero e = new EspacioParqueadero();
        e.setParqueadero(p);
        e.setCodigo(codigo);
        e.setTipoVehiculo(tipo);
        e.setNivel(nivel);
        return e;
    }
}
