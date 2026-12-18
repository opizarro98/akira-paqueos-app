package com.akira.parqueos.catalogo.dto;

import com.akira.parqueos.catalogo.domain.Configuracion;
import com.akira.parqueos.catalogo.domain.TipoDato;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ConfiguracionDtos {

    private ConfiguracionDtos() {
    }

    public record ConfiguracionRequest(
            @NotBlank @Size(max = 2000) String valor,
            TipoDato tipoDato,
            @Size(max = 300) String descripcion) {
    }

    public record ConfiguracionResponse(Long id, Long parqueaderoId, String clave, String valor, TipoDato tipoDato,
                                        String descripcion, boolean editable) {

        public static ConfiguracionResponse de(Configuracion c) {
            return new ConfiguracionResponse(c.getId(), c.getParqueaderoId(), c.getClave(), c.getValor(),
                    c.getTipoDato(), c.getDescripcion(), c.isEditable());
        }
    }
}
