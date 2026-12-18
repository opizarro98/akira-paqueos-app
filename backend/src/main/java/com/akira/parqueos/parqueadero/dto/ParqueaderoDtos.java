package com.akira.parqueos.parqueadero.dto;

import com.akira.parqueos.parqueadero.domain.EspacioParqueadero;
import com.akira.parqueos.parqueadero.domain.EstadoEspacio;
import com.akira.parqueos.parqueadero.domain.Parqueadero;
import com.akira.parqueos.parqueadero.domain.ParqueaderoConfiguracion;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.time.ZoneId;

public final class ParqueaderoDtos {

    private ParqueaderoDtos() {
    }

    public record ParqueaderoRequest(
            @NotNull Long empresaId,
            @NotBlank @Pattern(regexp = "^[A-Z0-9_-]{1,20}$", message = "Código: mayúsculas, números, - o _") String codigo,
            @NotBlank @Size(max = 200) String nombreComercial,
            @Size(max = 20) String ruc,
            @NotBlank @Size(max = 300) String direccion,
            @Size(max = 30) String telefono,
            @Email @Size(max = 150) String email,
            @Size(max = 500) String logoUrl,
            @Size(max = 50) String zonaHoraria,
            @NotNull @Min(1) @Max(100000) Integer capacidadTotal) {

        @AssertTrue(message = "Zona horaria inválida")
        public boolean isZonaHorariaValida() {
            if (zonaHoraria == null || zonaHoraria.isBlank()) {
                return true;
            }
            try {
                ZoneId.of(zonaHoraria);
                return true;
            } catch (RuntimeException e) {
                return false;
            }
        }
    }

    public record ParqueaderoResponse(Long id, Long empresaId, String empresaNombre, String codigo,
                                      String nombreComercial, String ruc, String direccion, String telefono,
                                      String email, String logoUrl, String zonaHoraria, int capacidadTotal,
                                      int espaciosDisponibles, int espaciosOcupados, boolean activo) {

        public static ParqueaderoResponse de(Parqueadero p) {
            return new ParqueaderoResponse(p.getId(), p.getEmpresa().getId(), p.getEmpresa().getNombreComercial(),
                    p.getCodigo(), p.getNombreComercial(), p.getRuc(), p.getDireccion(), p.getTelefono(),
                    p.getEmail(), p.getLogoUrl(), p.getZonaHoraria(), p.getCapacidadTotal(),
                    p.getEspaciosDisponibles(), p.espaciosOcupados(), p.isActivo());
        }
    }

    public record ConfiguracionParqueaderoRequest(
            boolean abierto24h,
            LocalTime horaApertura,
            LocalTime horaCierre,
            @NotNull @Min(0) @Max(240) Integer toleranciaSalidaMin,
            @NotBlank @Pattern(regexp = "^[A-Z0-9-]{1,10}$") String prefijoTicket,
            @NotBlank @Pattern(regexp = "^[A-Z0-9-]{1,10}$") String prefijoComprobante,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String moneda,
            @NotNull Short ticketAnchoMm,
            boolean ticketMostrarLogo,
            boolean ticketMostrarQr,
            boolean ticketMostrarBarras,
            @Size(max = 500) String ticketMensaje,
            @Size(max = 500) String ticketPie) {

        @AssertTrue(message = "Indique hora de apertura y cierre, o marque abierto 24 horas")
        public boolean isHorarioValido() {
            return abierto24h || (horaApertura != null && horaCierre != null);
        }

        @AssertTrue(message = "El ancho del ticket debe ser 58 u 80 mm")
        public boolean isAnchoValido() {
            return ticketAnchoMm == null || ticketAnchoMm == 58 || ticketAnchoMm == 80;
        }
    }

    public record ConfiguracionParqueaderoResponse(Long parqueaderoId, boolean abierto24h, LocalTime horaApertura,
                                                   LocalTime horaCierre, int toleranciaSalidaMin, String prefijoTicket,
                                                   String prefijoComprobante, String moneda, short ticketAnchoMm,
                                                   boolean ticketMostrarLogo, boolean ticketMostrarQr,
                                                   boolean ticketMostrarBarras, String ticketMensaje,
                                                   String ticketPie) {

        public static ConfiguracionParqueaderoResponse de(ParqueaderoConfiguracion c) {
            return new ConfiguracionParqueaderoResponse(c.getParqueaderoId(), c.isAbierto24h(), c.getHoraApertura(),
                    c.getHoraCierre(), c.getToleranciaSalidaMin(), c.getPrefijoTicket(), c.getPrefijoComprobante(),
                    c.getMoneda(), c.getTicketAnchoMm(), c.isTicketMostrarLogo(), c.isTicketMostrarQr(),
                    c.isTicketMostrarBarras(), c.getTicketMensaje(), c.getTicketPie());
        }
    }

    public record EspacioRequest(
            @NotBlank @Pattern(regexp = "^[A-Z0-9-]{1,20}$") String codigo,
            Long tipoVehiculoId,
            @Size(max = 20) String nivel) {
    }

    public record GenerarEspaciosRequest(
            @NotBlank @Pattern(regexp = "^[A-Z0-9-]{0,10}$") String prefijo,
            @NotNull @Min(1) @Max(2000) Integer cantidad,
            @Min(1) Integer numeroInicial,
            Long tipoVehiculoId,
            @Size(max = 20) String nivel) {
    }

    public record EstadoEspacioRequest(@NotNull EstadoEspacio estado) {
    }

    public record EspacioResponse(Long id, Long parqueaderoId, String codigo, Long tipoVehiculoId,
                                  String tipoVehiculoNombre, String nivel, EstadoEspacio estado, boolean activo) {

        public static EspacioResponse de(EspacioParqueadero e) {
            return new EspacioResponse(e.getId(), e.getParqueadero().getId(), e.getCodigo(),
                    e.getTipoVehiculo() == null ? null : e.getTipoVehiculo().getId(),
                    e.getTipoVehiculo() == null ? null : e.getTipoVehiculo().getNombre(),
                    e.getNivel(), e.getEstado(), e.isActivo());
        }
    }
}
