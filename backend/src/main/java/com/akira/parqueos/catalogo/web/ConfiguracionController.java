package com.akira.parqueos.catalogo.web;

import com.akira.parqueos.catalogo.dto.ConfiguracionDtos.ConfiguracionRequest;
import com.akira.parqueos.catalogo.dto.ConfiguracionDtos.ConfiguracionResponse;
import com.akira.parqueos.catalogo.service.ConfiguracionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/configuraciones")
@RequiredArgsConstructor
@Tag(name = "Configuraciones", description = "Parámetros generales y por parqueadero")
public class ConfiguracionController {

    private final ConfiguracionService service;

    @GetMapping
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    @Operation(summary = "Parámetros globales, o los del parqueadero si se indica parqueaderoId")
    public List<ConfiguracionResponse> listar(@RequestParam(required = false) Long parqueaderoId) {
        return service.listar(parqueaderoId);
    }

    @PutMapping("/{clave}")
    @PreAuthorize("hasAuthority('CONFIG_GESTIONAR')")
    @Operation(summary = "Guardar un parámetro global o, con parqueaderoId, sobrescribirlo para un parqueadero")
    public ConfiguracionResponse guardar(@PathVariable String clave,
                                         @RequestParam(required = false) Long parqueaderoId,
                                         @Valid @RequestBody ConfiguracionRequest req) {
        return service.guardar(parqueaderoId, clave, req);
    }
}
