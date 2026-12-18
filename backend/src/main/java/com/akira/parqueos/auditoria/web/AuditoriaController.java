package com.akira.parqueos.auditoria.web;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.dto.AuditoriaDtos.AuditoriaResponse;
import com.akira.parqueos.auditoria.repository.AuditoriaRepository;
import com.akira.parqueos.common.web.PaginaResponse;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consulta de auditoría (solo lectura: los registros son inmutables). */
@RestController
@RequestMapping("/api/auditoria")
@RequiredArgsConstructor
@Tag(name = "Auditoría")
public class AuditoriaController {

    private final AuditoriaRepository repository;
    private final ContextoSeguridad contexto;

    @GetMapping
    @PreAuthorize("hasAuthority('AUDITORIA_VER')")
    @Transactional(readOnly = true)
    @Operation(summary = "Buscar registros de auditoría con filtros")
    public PaginaResponse<AuditoriaResponse> buscar(
            @RequestParam(required = false) Long parqueaderoId,
            @RequestParam(required = false) Long usuarioId,
            @RequestParam(required = false) OperacionAuditoria operacion,
            @RequestParam(required = false) String entidad,
            @RequestParam(required = false) Instant desde,
            @RequestParam(required = false) Instant hasta,
            @PageableDefault(size = 50, sort = "fecha", direction = Sort.Direction.DESC) Pageable pageable) {
        Optional<Set<Long>> alcance = contexto.alcance(Permisos.AUDITORIA_VER);
        if (parqueaderoId != null) {
            contexto.requierePermisoEn(parqueaderoId, Permisos.AUDITORIA_VER);
        }
        boolean todos = alcance.isEmpty();
        List<Long> ids = alcance.map(s -> s.isEmpty() ? List.of(-1L) : List.copyOf(s)).orElse(List.of(-1L));
        return PaginaResponse.de(repository.buscar(todos, ids, parqueaderoId, usuarioId, operacion, entidad, desde,
                hasta, pageable), AuditoriaResponse::de);
    }
}
