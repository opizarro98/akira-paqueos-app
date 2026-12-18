package com.akira.parqueos.catalogo.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.catalogo.domain.CategoriaMetodoPago;
import com.akira.parqueos.catalogo.domain.MetodoPago;
import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import com.akira.parqueos.catalogo.dto.CatalogoDtos.MetodoPagoRequest;
import com.akira.parqueos.catalogo.dto.CatalogoDtos.MetodoPagoResponse;
import com.akira.parqueos.catalogo.dto.CatalogoDtos.TipoVehiculoRequest;
import com.akira.parqueos.catalogo.dto.CatalogoDtos.TipoVehiculoResponse;
import com.akira.parqueos.catalogo.repository.MetodoPagoRepository;
import com.akira.parqueos.catalogo.repository.TipoVehiculoRepository;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catálogos globales: tipos de vehículo y métodos de pago. Modificarlos requiere permiso global. */
@Service
@RequiredArgsConstructor
public class CatalogoService {

    private final TipoVehiculoRepository tipoRepository;
    private final MetodoPagoRepository metodoRepository;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public List<TipoVehiculoResponse> tiposVehiculo(boolean soloActivos) {
        return tipoRepository.findAllByOrderByOrdenAscNombreAsc().stream()
                .filter(t -> !soloActivos || t.isActivo())
                .map(TipoVehiculoResponse::de).toList();
    }

    @Transactional
    public TipoVehiculoResponse crearTipo(TipoVehiculoRequest req) {
        contexto.requierePermisoGlobal(Permisos.CONFIG_GESTIONAR);
        if (tipoRepository.existsByCodigo(req.codigo())) {
            throw new ConflictoException("Ya existe el tipo de vehículo " + req.codigo());
        }
        TipoVehiculo t = new TipoVehiculo();
        aplicar(t, req);
        tipoRepository.save(t);
        auditoria.registrar(OperacionAuditoria.CREAR, "tipos_vehiculo", t.getId(), null, null,
                TipoVehiculoResponse.de(t));
        return TipoVehiculoResponse.de(t);
    }

    @Transactional
    public TipoVehiculoResponse actualizarTipo(Long id, TipoVehiculoRequest req) {
        contexto.requierePermisoGlobal(Permisos.CONFIG_GESTIONAR);
        TipoVehiculo t = tipoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tipo de vehículo", id));
        if (!t.getCodigo().equals(req.codigo())) {
            throw new ReglaNegocioException("CODIGO_NO_MODIFICABLE", "El código no se puede modificar");
        }
        TipoVehiculoResponse antes = TipoVehiculoResponse.de(t);
        aplicar(t, req);
        tipoRepository.flush();
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "tipos_vehiculo", id, null, antes,
                TipoVehiculoResponse.de(t));
        return TipoVehiculoResponse.de(t);
    }

    @Transactional
    public TipoVehiculoResponse estadoTipo(Long id, boolean activo) {
        contexto.requierePermisoGlobal(Permisos.CONFIG_GESTIONAR);
        TipoVehiculo t = tipoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Tipo de vehículo", id));
        t.setActivo(activo);
        auditoria.registrar(activo ? OperacionAuditoria.ACTIVAR : OperacionAuditoria.DESACTIVAR, "tipos_vehiculo",
                id, null, null, null);
        return TipoVehiculoResponse.de(t);
    }

    @Transactional(readOnly = true)
    public List<MetodoPagoResponse> metodosPago(boolean soloActivos) {
        return metodoRepository.findAllByOrderByOrdenAscNombreAsc().stream()
                .filter(m -> !soloActivos || m.isActivo())
                .map(MetodoPagoResponse::de).toList();
    }

    @Transactional
    public MetodoPagoResponse crearMetodo(MetodoPagoRequest req) {
        contexto.requierePermisoGlobal(Permisos.CONFIG_GESTIONAR);
        if (metodoRepository.existsByCodigo(req.codigo())) {
            throw new ConflictoException("Ya existe el método de pago " + req.codigo());
        }
        MetodoPago m = new MetodoPago();
        aplicar(m, req);
        metodoRepository.save(m);
        auditoria.registrar(OperacionAuditoria.CREAR, "metodos_pago", m.getId(), null, null,
                MetodoPagoResponse.de(m));
        return MetodoPagoResponse.de(m);
    }

    @Transactional
    public MetodoPagoResponse actualizarMetodo(Long id, MetodoPagoRequest req) {
        contexto.requierePermisoGlobal(Permisos.CONFIG_GESTIONAR);
        MetodoPago m = metodoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Método de pago", id));
        if (!m.getCodigo().equals(req.codigo()) || m.getCategoria() != req.categoria()) {
            throw new ReglaNegocioException("CODIGO_NO_MODIFICABLE",
                    "El código y la categoría no se pueden modificar (afectarían los cierres de caja)");
        }
        MetodoPagoResponse antes = MetodoPagoResponse.de(m);
        aplicar(m, req);
        metodoRepository.flush();
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "metodos_pago", id, null, antes, MetodoPagoResponse.de(m));
        return MetodoPagoResponse.de(m);
    }

    @Transactional
    public MetodoPagoResponse estadoMetodo(Long id, boolean activo) {
        contexto.requierePermisoGlobal(Permisos.CONFIG_GESTIONAR);
        MetodoPago m = metodoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Método de pago", id));
        if (!activo && "EFECTIVO".equals(m.getCodigo())) {
            throw new ReglaNegocioException("METODO_PROTEGIDO", "El método EFECTIVO no se puede desactivar");
        }
        m.setActivo(activo);
        auditoria.registrar(activo ? OperacionAuditoria.ACTIVAR : OperacionAuditoria.DESACTIVAR, "metodos_pago",
                id, null, null, null);
        return MetodoPagoResponse.de(m);
    }

    private static void aplicar(TipoVehiculo t, TipoVehiculoRequest req) {
        t.setCodigo(req.codigo());
        t.setNombre(req.nombre().trim());
        t.setDescripcion(req.descripcion());
        t.setIcono(req.icono());
        t.setOrden(req.orden());
    }

    private static void aplicar(MetodoPago m, MetodoPagoRequest req) {
        m.setCodigo(req.codigo());
        m.setNombre(req.nombre().trim());
        m.setCategoria(req.categoria());
        m.setRequiereReferencia(req.requiereReferencia());
        m.setPermiteVuelto(req.permiteVuelto() && req.categoria() == CategoriaMetodoPago.EFECTIVO);
        m.setOrden(req.orden());
    }
}
