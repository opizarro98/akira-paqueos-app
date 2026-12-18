package com.akira.parqueos.tarifa.dto;

import com.akira.parqueos.tarifa.domain.Redondeo;
import com.akira.parqueos.tarifa.domain.Tarifa;
import com.akira.parqueos.tarifa.domain.TarifaDetalle;
import com.akira.parqueos.tarifa.domain.TipoRegla;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

public final class TarifaDtos {

    private TarifaDtos() {
    }

    public record DetalleRequest(
            @NotNull TipoRegla tipoRegla,
            @Min(0) @Max(999) short orden,
            @NotNull @Min(0) Integer minutosDesde,
            @Min(1) Integer minutosHasta,
            @NotNull @Min(1) @Max(44640) Integer unidadMinutos,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal valorUnidad,
            Redondeo redondeo,
            LocalTime horaInicio,
            LocalTime horaFin,
            @Pattern(regexp = "^[1-7](,[1-7]){0,6}$", message = "Días: números 1-7 separados por coma") String diasSemana,
            @Size(max = 200) String descripcion) {
    }

    public record TarifaRequest(
            @NotNull Long parqueaderoId,
            @NotNull Long tipoVehiculoId,
            @NotBlank @Size(max = 100) String nombre,
            @Size(max = 300) String descripcion,
            @NotNull @Min(0) @Max(1440) Integer toleranciaMinutos,
            @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal valorMinimo,
            @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal topeDiario,
            Instant vigenteDesde,
            Instant vigenteHasta,
            @NotEmpty(message = "Defina al menos una regla tarifaria") List<@Valid DetalleRequest> detalles) {
    }

    public record DetalleResponse(Long id, TipoRegla tipoRegla, short orden, int minutosDesde, Integer minutosHasta,
                                  int unidadMinutos, BigDecimal valorUnidad, Redondeo redondeo, LocalTime horaInicio,
                                  LocalTime horaFin, String diasSemana, String descripcion) {

        public static DetalleResponse de(TarifaDetalle d) {
            return new DetalleResponse(d.getId(), d.getTipoRegla(), d.getOrden(), d.getMinutosDesde(),
                    d.getMinutosHasta(), d.getUnidadMinutos(), d.getValorUnidad(), d.getRedondeo(), d.getHoraInicio(),
                    d.getHoraFin(), d.getDiasSemana(), d.getDescripcion());
        }
    }

    public record TarifaResumenResponse(Long id, Long parqueaderoId, Long tipoVehiculoId, String tipoVehiculoNombre,
                                        String nombre, Instant vigenteDesde, Instant vigenteHasta, boolean activo,
                                        boolean vigente) {

        public static TarifaResumenResponse de(Tarifa t) {
            return new TarifaResumenResponse(t.getId(), t.getParqueadero().getId(), t.getTipoVehiculo().getId(),
                    t.getTipoVehiculo().getNombre(), t.getNombre(), t.getVigenteDesde(), t.getVigenteHasta(),
                    t.isActivo(), t.vigenteEn(Instant.now()));
        }
    }

    public record TarifaResponse(Long id, Long parqueaderoId, Long tipoVehiculoId, String tipoVehiculoCodigo,
                                 String tipoVehiculoNombre, String nombre, String descripcion, int toleranciaMinutos,
                                 BigDecimal valorMinimo, BigDecimal topeDiario, Instant vigenteDesde,
                                 Instant vigenteHasta, boolean activo, boolean vigente, boolean enUso,
                                 List<DetalleResponse> detalles) {

        public static TarifaResponse de(Tarifa t, boolean enUso) {
            return new TarifaResponse(t.getId(), t.getParqueadero().getId(), t.getTipoVehiculo().getId(),
                    t.getTipoVehiculo().getCodigo(), t.getTipoVehiculo().getNombre(), t.getNombre(),
                    t.getDescripcion(), t.getToleranciaMinutos(), t.getValorMinimo(), t.getTopeDiario(),
                    t.getVigenteDesde(), t.getVigenteHasta(), t.isActivo(), t.vigenteEn(Instant.now()), enUso,
                    t.getDetalles().stream().map(DetalleResponse::de).toList());
        }
    }
}
