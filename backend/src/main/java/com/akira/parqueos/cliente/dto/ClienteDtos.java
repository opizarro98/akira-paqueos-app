package com.akira.parqueos.cliente.dto;

import com.akira.parqueos.cliente.domain.Cliente;
import com.akira.parqueos.cliente.domain.TipoIdentificacion;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ClienteDtos {

    private ClienteDtos() {
    }

    public record ClienteRequest(
            @NotNull TipoIdentificacion tipoIdentificacion,
            @NotBlank @Pattern(regexp = "^[0-9A-Za-z-]{3,20}$") String identificacion,
            @NotBlank @Size(max = 200) String nombres,
            @Email @Size(max = 150) String email,
            @Size(max = 30) String telefono,
            @Size(max = 300) String direccion) {
    }

    public record ClienteResponse(Long id, Long empresaId, TipoIdentificacion tipoIdentificacion,
                                  String identificacion, String nombres, String email, String telefono,
                                  String direccion, boolean activo) {

        public static ClienteResponse de(Cliente c) {
            return new ClienteResponse(c.getId(), c.getEmpresaId(), c.getTipoIdentificacion(), c.getIdentificacion(),
                    c.getNombres(), c.getEmail(), c.getTelefono(), c.getDireccion(), c.isActivo());
        }
    }
}
