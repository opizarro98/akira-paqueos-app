package com.akira.parqueos.auditoria.dto;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.domain.RegistroAuditoria;
import com.akira.parqueos.auditoria.domain.ResultadoAuditoria;
import java.time.Instant;

public final class AuditoriaDtos {

    private AuditoriaDtos() {
    }

    public record AuditoriaResponse(Long id, Instant fecha, Long usuarioId, String username, Long parqueaderoId,
                                    OperacionAuditoria operacion, String entidad, String entidadId,
                                    String descripcion, String valoresAnteriores, String valoresNuevos, String ip,
                                    ResultadoAuditoria resultado) {

        public static AuditoriaResponse de(RegistroAuditoria a) {
            return new AuditoriaResponse(a.getId(), a.getFecha(), a.getUsuarioId(), a.getUsername(),
                    a.getParqueaderoId(), a.getOperacion(), a.getEntidad(), a.getEntidadId(), a.getDescripcion(),
                    a.getValoresAnteriores(), a.getValoresNuevos(), a.getIp(), a.getResultado());
        }
    }
}
