package com.akira.parqueos.empresa.dto;

import com.akira.parqueos.empresa.domain.Empresa;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class EmpresaDtos {

    private EmpresaDtos() {
    }

    public record EmpresaRequest(
            @NotBlank @Size(max = 200) String razonSocial,
            @NotBlank @Size(max = 200) String nombreComercial,
            @NotBlank @Pattern(regexp = "^[0-9A-Za-z-]{5,20}$", message = "RUC inválido") String ruc,
            @Size(max = 300) String direccion,
            @Size(max = 30) String telefono,
            @Email @Size(max = 150) String email,
            @Size(max = 500) String logoUrl) {
    }

    public record EmpresaResponse(Long id, String razonSocial, String nombreComercial, String ruc, String direccion,
                                  String telefono, String email, String logoUrl, boolean activo, Instant creadoEn) {

        public static EmpresaResponse de(Empresa e) {
            return new EmpresaResponse(e.getId(), e.getRazonSocial(), e.getNombreComercial(), e.getRuc(),
                    e.getDireccion(), e.getTelefono(), e.getEmail(), e.getLogoUrl(), e.isActivo(), e.getCreadoEn());
        }
    }
}
