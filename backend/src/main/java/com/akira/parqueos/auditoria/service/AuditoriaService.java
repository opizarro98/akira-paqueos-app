package com.akira.parqueos.auditoria.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.domain.RegistroAuditoria;
import com.akira.parqueos.auditoria.domain.ResultadoAuditoria;
import com.akira.parqueos.auditoria.repository.AuditoriaRepository;
import com.akira.parqueos.common.web.RequestUtils;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.UsuarioAutenticado;
import java.time.Instant;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registro de operaciones importantes. Se ejecuta dentro de la transacción del negocio:
 * si la operación falla, su registro tampoco queda (salvo que la operación lo decida).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final AuditoriaRepository repository;
    private final ContextoSeguridad contexto;
    private final JsonMapper jsonMapper;

    @Builder
    public record Evento(OperacionAuditoria operacion, String entidad, Object entidadId, Long parqueaderoId,
                         String descripcion, Object antes, Object despues, Long usuarioId, String username,
                         ResultadoAuditoria resultado) {
    }

    @Transactional
    public void registrar(Evento evento) {
        RegistroAuditoria r = new RegistroAuditoria();
        r.setFecha(Instant.now());
        r.setOperacion(evento.operacion());
        r.setEntidad(evento.entidad());
        r.setEntidadId(evento.entidadId() == null ? null : evento.entidadId().toString());
        r.setDescripcion(truncar(evento.descripcion(), 500));
        r.setValoresAnteriores(json(evento.antes()));
        r.setValoresNuevos(json(evento.despues()));
        r.setResultado(evento.resultado() == null ? ResultadoAuditoria.EXITO : evento.resultado());
        r.setIp(RequestUtils.ipCliente());
        r.setUserAgent(RequestUtils.userAgent());

        UsuarioAutenticado actual = contexto.usuarioOpcional().orElse(null);
        r.setUsuarioId(evento.usuarioId() != null ? evento.usuarioId() : actual == null ? null : actual.id());
        r.setUsername(evento.username() != null ? truncar(evento.username(), 60)
                : actual == null ? null : actual.username());
        r.setParqueaderoId(evento.parqueaderoId() != null ? evento.parqueaderoId()
                : actual == null ? null : actual.parqueaderoActual());
        repository.save(r);
    }

    /** Atajo para operaciones del usuario actual sobre una entidad. */
    public void registrar(OperacionAuditoria operacion, String entidad, Object entidadId, Long parqueaderoId,
                          Object antes, Object despues) {
        registrar(Evento.builder().operacion(operacion).entidad(entidad).entidadId(entidadId)
                .parqueaderoId(parqueaderoId).antes(antes).despues(despues).build());
    }

    private String json(Object valor) {
        if (valor == null) {
            return null;
        }
        try {
            return jsonMapper.writeValueAsString(valor);
        } catch (RuntimeException e) {
            log.warn("No se pudo serializar valor de auditoría: {}", e.getMessage());
            return null;
        }
    }

    private static String truncar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
