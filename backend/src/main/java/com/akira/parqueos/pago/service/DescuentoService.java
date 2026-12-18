package com.akira.parqueos.pago.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.pago.domain.Descuento;
import com.akira.parqueos.pago.dto.DescuentoDtos.DescuentoRequest;
import com.akira.parqueos.pago.dto.DescuentoDtos.DescuentoResponse;
import com.akira.parqueos.pago.repository.DescuentoRepository;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Descuentos de un parqueadero o globales (parqueaderoId nulo, requieren permiso global). */
@Service
@RequiredArgsConstructor
public class DescuentoService {

    private final DescuentoRepository repository;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public List<DescuentoResponse> listar(Long parqueaderoId) {
        UsuarioAutenticado u = contexto.usuario();
        if (parqueaderoId != null) {
            contexto.requiereAcceso(parqueaderoId);
            return repository.findDisponibles(List.of(parqueaderoId)).stream().map(DescuentoResponse::de).toList();
        }
        if (u.tieneAccesoGlobal()) {
            return repository.findAllByOrderByNombreAsc().stream().map(DescuentoResponse::de).toList();
        }
        List<Long> ids = u.permisosPorParqueadero().keySet().stream().toList();
        return repository.findDisponibles(ids.isEmpty() ? List.of(-1L) : ids).stream()
                .map(DescuentoResponse::de).toList();
    }

    @Transactional
    public DescuentoResponse crear(DescuentoRequest req) {
        verificarPermiso(req.parqueaderoId());
        Descuento d = new Descuento();
        aplicar(d, req);
        repository.saveAndFlush(d);
        auditoria.registrar(OperacionAuditoria.CREAR, "descuentos", d.getId(), req.parqueaderoId(), null,
                DescuentoResponse.de(d));
        return DescuentoResponse.de(d);
    }

    @Transactional
    public DescuentoResponse actualizar(Long id, DescuentoRequest req) {
        Descuento d = buscar(id);
        verificarPermiso(d.getParqueaderoId());
        if (!Objects.equals(d.getParqueaderoId(), req.parqueaderoId())) {
            throw new ReglaNegocioException("DESCUENTO_NO_MODIFICABLE", "No se puede cambiar el alcance del descuento");
        }
        DescuentoResponse antes = DescuentoResponse.de(d);
        aplicar(d, req);
        repository.flush();
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "descuentos", id, d.getParqueaderoId(), antes,
                DescuentoResponse.de(d));
        return DescuentoResponse.de(d);
    }

    @Transactional
    public DescuentoResponse cambiarEstado(Long id, boolean activo) {
        Descuento d = buscar(id);
        verificarPermiso(d.getParqueaderoId());
        d.setActivo(activo);
        auditoria.registrar(activo ? OperacionAuditoria.ACTIVAR : OperacionAuditoria.DESACTIVAR, "descuentos", id,
                d.getParqueaderoId(), null, null);
        return DescuentoResponse.de(d);
    }

    private void verificarPermiso(Long parqueaderoId) {
        if (parqueaderoId == null) {
            contexto.requierePermisoGlobal(Permisos.DESCUENTO_GESTIONAR);
        } else {
            contexto.requierePermisoEn(parqueaderoId, Permisos.DESCUENTO_GESTIONAR);
        }
    }

    private Descuento buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Descuento", id));
    }

    private static void aplicar(Descuento d, DescuentoRequest req) {
        d.setParqueaderoId(req.parqueaderoId());
        d.setCodigo(req.codigo());
        d.setNombre(req.nombre().trim());
        d.setTipo(req.tipo());
        d.setValor(req.valor());
        d.setRequiereAutorizacion(req.requiereAutorizacion());
        d.setVigenteDesde(req.vigenteDesde());
        d.setVigenteHasta(req.vigenteHasta());
    }
}
