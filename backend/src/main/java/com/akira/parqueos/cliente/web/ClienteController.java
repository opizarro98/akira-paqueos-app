package com.akira.parqueos.cliente.web;

import com.akira.parqueos.cliente.dto.ClienteDtos.ClienteRequest;
import com.akira.parqueos.cliente.dto.ClienteDtos.ClienteResponse;
import com.akira.parqueos.cliente.service.ClienteService;
import com.akira.parqueos.common.web.PaginaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clientes")
@RequiredArgsConstructor
@Tag(name = "Clientes", description = "Requiere el encabezado X-Parqueadero-Id")
public class ClienteController {

    private final ClienteService service;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('CLIENTE_GESTIONAR', 'PAGO_REGISTRAR')")
    @Operation(summary = "Buscar clientes por nombre o identificación")
    public PaginaResponse<ClienteResponse> buscar(
            @RequestParam(required = false) String q,
            @PageableDefault(size = 20, sort = "nombres", direction = Sort.Direction.ASC) Pageable pageable) {
        return service.buscar(q, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('CLIENTE_GESTIONAR', 'PAGO_REGISTRAR')")
    public ClienteResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CLIENTE_GESTIONAR')")
    public ClienteResponse crear(@Valid @RequestBody ClienteRequest req) {
        return service.crear(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CLIENTE_GESTIONAR')")
    public ClienteResponse actualizar(@PathVariable Long id, @Valid @RequestBody ClienteRequest req) {
        return service.actualizar(id, req);
    }
}
