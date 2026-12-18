package com.akira.parqueos.empresa.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.empresa.domain.Empresa;
import com.akira.parqueos.empresa.dto.EmpresaDtos.EmpresaRequest;
import com.akira.parqueos.empresa.dto.EmpresaDtos.EmpresaResponse;
import com.akira.parqueos.empresa.repository.EmpresaRepository;
import com.akira.parqueos.parqueadero.repository.ParqueaderoRepository;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmpresaService {

    private static final String ENTIDAD = "empresas";

    private final EmpresaRepository repository;
    private final ParqueaderoRepository parqueaderoRepository;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    /** Con acceso global: todas. Si no, las empresas de sus parqueaderos. */
    @Transactional(readOnly = true)
    public List<EmpresaResponse> listar() {
        UsuarioAutenticado u = contexto.usuario();
        if (u.tieneAccesoGlobal()) {
            return repository.findAll().stream().map(EmpresaResponse::de).toList();
        }
        return parqueaderoRepository.findByIdInOrderByNombreComercialAsc(u.permisosPorParqueadero().keySet())
                .stream().map(p -> p.getEmpresa()).distinct().map(EmpresaResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public EmpresaResponse obtener(Long id) {
        return EmpresaResponse.de(buscar(id));
    }

    @Transactional
    public EmpresaResponse crear(EmpresaRequest req) {
        if (repository.existsByRuc(req.ruc().trim())) {
            throw new ConflictoException("Ya existe una empresa con el RUC " + req.ruc());
        }
        Empresa e = new Empresa();
        aplicar(e, req);
        repository.save(e);
        EmpresaResponse r = EmpresaResponse.de(e);
        auditoria.registrar(OperacionAuditoria.CREAR, ENTIDAD, e.getId(), null, null, r);
        return r;
    }

    @Transactional
    public EmpresaResponse actualizar(Long id, EmpresaRequest req) {
        Empresa e = buscar(id);
        if (repository.existsByRucAndIdNot(req.ruc().trim(), id)) {
            throw new ConflictoException("Ya existe una empresa con el RUC " + req.ruc());
        }
        EmpresaResponse antes = EmpresaResponse.de(e);
        aplicar(e, req);
        repository.flush();
        EmpresaResponse despues = EmpresaResponse.de(e);
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, ENTIDAD, id, null, antes, despues);
        return despues;
    }

    @Transactional
    public EmpresaResponse cambiarEstado(Long id, boolean activo) {
        Empresa e = buscar(id);
        e.setActivo(activo);
        auditoria.registrar(activo ? OperacionAuditoria.ACTIVAR : OperacionAuditoria.DESACTIVAR, ENTIDAD, id,
                null, null, null);
        return EmpresaResponse.de(e);
    }

    private Empresa buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Empresa", id));
    }

    private static void aplicar(Empresa e, EmpresaRequest req) {
        e.setRazonSocial(req.razonSocial().trim());
        e.setNombreComercial(req.nombreComercial().trim());
        e.setRuc(req.ruc().trim());
        e.setDireccion(req.direccion());
        e.setTelefono(req.telefono());
        e.setEmail(req.email());
        e.setLogoUrl(req.logoUrl());
    }
}
