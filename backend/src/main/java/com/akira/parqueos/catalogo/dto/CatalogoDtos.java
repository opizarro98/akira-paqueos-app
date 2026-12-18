package com.akira.parqueos.catalogo.dto;

import com.akira.parqueos.catalogo.domain.CategoriaMetodoPago;
import com.akira.parqueos.catalogo.domain.MetodoPago;
import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CatalogoDtos {

    private CatalogoDtos() {
    }

    public record TipoVehiculoRequest(
            @NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,29}$") String codigo,
            @NotBlank @Size(max = 100) String nombre,
            @Size(max = 300) String descripcion,
            @Size(max = 50) String icono,
            @Min(0) @Max(999) short orden) {
    }

    public record TipoVehiculoResponse(Long id, String codigo, String nombre, String descripcion, String icono,
                                       short orden, boolean activo) {

        public static TipoVehiculoResponse de(TipoVehiculo t) {
            return new TipoVehiculoResponse(t.getId(), t.getCodigo(), t.getNombre(), t.getDescripcion(),
                    t.getIcono(), t.getOrden(), t.isActivo());
        }
    }

    public record MetodoPagoRequest(
            @NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,29}$") String codigo,
            @NotBlank @Size(max = 100) String nombre,
            @NotNull CategoriaMetodoPago categoria,
            boolean requiereReferencia,
            boolean permiteVuelto,
            @Min(0) @Max(999) short orden) {
    }

    public record MetodoPagoResponse(Long id, String codigo, String nombre, CategoriaMetodoPago categoria,
                                     boolean requiereReferencia, boolean permiteVuelto, short orden, boolean activo) {

        public static MetodoPagoResponse de(MetodoPago m) {
            return new MetodoPagoResponse(m.getId(), m.getCodigo(), m.getNombre(), m.getCategoria(),
                    m.isRequiereReferencia(), m.isPermiteVuelto(), m.getOrden(), m.isActivo());
        }
    }
}
