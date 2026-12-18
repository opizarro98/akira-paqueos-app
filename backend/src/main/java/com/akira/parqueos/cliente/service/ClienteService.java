package com.akira.parqueos.cliente.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.cliente.domain.Cliente;
import com.akira.parqueos.cliente.dto.ClienteDtos.ClienteRequest;
import com.akira.parqueos.cliente.dto.ClienteDtos.ClienteResponse;
import com.akira.parqueos.cliente.repository.ClienteRepository;
import com.akira.parqueos.common.exception.AccesoDenegadoException;
import com.akira.parqueos.common.exception.ConflictoException;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.parqueadero.service.ParqueaderoService;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los clientes pertenecen a la empresa del parqueadero seleccionado (X-Parqueadero-Id),
 * así se comparten entre los parqueaderos de una misma empresa.
 */
@Service
@RequiredArgsConstructor
public class ClienteService {

    private final ClienteRepository repository;
    private final ParqueaderoService parqueaderoService;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;

    @Transactional(readOnly = true)
    public PaginaResponse<ClienteResponse> buscar(String q, Pageable pageable) {
        Long empresaId = empresaActual();
        String filtro = q == null || q.isBlank() ? null : q.trim();
        return PaginaResponse.de(repository.buscar(List.of(empresaId), filtro, pageable), ClienteResponse::de);
    }

    @Transactional(readOnly = true)
    public ClienteResponse obtener(Long id) {
        return ClienteResponse.de(buscarEnEmpresa(id));
    }

    @Transactional
    public ClienteResponse crear(ClienteRequest req) {
        contexto.requierePermisoEn(contexto.parqueaderoActual(), Permisos.CLIENTE_GESTIONAR);
        Long empresaId = empresaActual();
        if (repository.existsByEmpresaIdAndIdentificacion(empresaId, req.identificacion())) {
            throw new ConflictoException("Ya existe un cliente con la identificación " + req.identificacion());
        }
        Cliente c = new Cliente();
        c.setEmpresaId(empresaId);
        aplicar(c, req);
        repository.save(c);
        auditoria.registrar(OperacionAuditoria.CREAR, "clientes", c.getId(), null, null, ClienteResponse.de(c));
        return ClienteResponse.de(c);
    }

    @Transactional
    public ClienteResponse actualizar(Long id, ClienteRequest req) {
        contexto.requierePermisoEn(contexto.parqueaderoActual(), Permisos.CLIENTE_GESTIONAR);
        Cliente c = buscarEnEmpresa(id);
        if (!c.getIdentificacion().equals(req.identificacion())
                && repository.existsByEmpresaIdAndIdentificacion(c.getEmpresaId(), req.identificacion())) {
            throw new ConflictoException("Ya existe un cliente con la identificación " + req.identificacion());
        }
        ClienteResponse antes = ClienteResponse.de(c);
        aplicar(c, req);
        repository.flush();
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "clientes", id, null, antes, ClienteResponse.de(c));
        return ClienteResponse.de(c);
    }

    private Long empresaActual() {
        return parqueaderoService.buscar(contexto.parqueaderoActual()).getEmpresa().getId();
    }

    private Cliente buscarEnEmpresa(Long id) {
        Cliente c = repository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Cliente", id));
        if (!c.getEmpresaId().equals(empresaActual())) {
            throw new AccesoDenegadoException("El cliente no pertenece a la empresa del parqueadero seleccionado");
        }
        return c;
    }

    private static void aplicar(Cliente c, ClienteRequest req) {
        c.setTipoIdentificacion(req.tipoIdentificacion());
        c.setIdentificacion(req.identificacion().trim());
        c.setNombres(req.nombres().trim());
        c.setEmail(req.email());
        c.setTelefono(req.telefono());
        c.setDireccion(req.direccion());
    }
}
