package com.akira.parqueos.pago.dto;

import com.akira.parqueos.pago.domain.Descuento;
import com.akira.parqueos.pago.domain.TipoDescuento;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

public final class DescuentoDtos {

    private DescuentoDtos() {
    }

    public record DescuentoRequest(
            Long parqueaderoId,
            @NotBlank @Pattern(regexp = "^[A-Z0-9_-]{2,30}$") String codigo,
            @NotBlank @Size(max = 100) String nombre,
            @NotNull TipoDescuento tipo,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valor,
            boolean requiereAutorizacion,
            Instant vigenteDesde,
            Instant vigenteHasta) {

        @AssertTrue(message = "El porcentaje no puede superar 100")
        public boolean isPorcentajeValido() {
            return tipo != TipoDescuento.PORCENTAJE || valor == null || valor.compareTo(BigDecimal.valueOf(100)) <= 0;
        }

        @AssertTrue(message = "La fecha de fin debe ser posterior a la de inicio")
        public boolean isVigenciaValida() {
            return vigenteDesde == null || vigenteHasta == null || vigenteHasta.isAfter(vigenteDesde);
        }
    }

    public record DescuentoResponse(Long id, Long parqueaderoId, String codigo, String nombre, TipoDescuento tipo,
                                    BigDecimal valor, boolean requiereAutorizacion, Instant vigenteDesde,
                                    Instant vigenteHasta, boolean activo) {

        public static DescuentoResponse de(Descuento d) {
            return new DescuentoResponse(d.getId(), d.getParqueaderoId(), d.getCodigo(), d.getNombre(), d.getTipo(),
                    d.getValor(), d.isRequiereAutorizacion(), d.getVigenteDesde(), d.getVigenteHasta(), d.isActivo());
        }
    }
}
