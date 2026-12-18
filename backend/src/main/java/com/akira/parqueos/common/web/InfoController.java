package com.akira.parqueos.common.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
@Tag(name = "Público", description = "Información pública del servicio")
public class InfoController {

    @GetMapping("/info")
    @Operation(summary = "Información del servicio y hora del servidor")
    public Map<String, Object> info() {
        return Map.of(
                "aplicacion", "Akira Parqueos",
                "version", "0.1.0",
                "horaServidor", OffsetDateTime.now().toString());
    }
}
