package com.akira.parqueos.auth.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.catalogo.service.ConfiguracionService;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.common.util.TokenUtils;
import com.akira.parqueos.common.web.RequestUtils;
import com.akira.parqueos.config.AppProperties;
import com.akira.parqueos.usuario.domain.PasswordResetToken;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.repository.PasswordResetTokenRepository;
import com.akira.parqueos.usuario.repository.SesionUsuarioRepository;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecuperacionPasswordService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final SesionUsuarioRepository sesionRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConfiguracionService configuracion;
    private final AuditoriaService auditoria;
    private final ApplicationEventPublisher eventos;
    private final AppProperties props;

    /** Evento publicado para enviar el correo una vez confirmada la transacción. */
    public record CorreoRecuperacionSolicitado(String email, String nombre, String enlace, int minutos) {
    }

    /**
     * Genera un enlace de recuperación si el correo corresponde a un usuario activo.
     * La respuesta al cliente es siempre la misma para no revelar qué correos existen.
     */
    @Transactional
    public void solicitar(String email) {
        usuarioRepository.findByEmailIgnoreCase(email.trim()).filter(Usuario::isActivo).ifPresent(usuario -> {
            Instant ahora = Instant.now();
            int minutos = configuracion.entero(null, "seguridad.password_reset_minutos", 30);
            tokenRepository.invalidarPendientes(usuario.getId(), ahora);

            String token = TokenUtils.generarToken();
            PasswordResetToken t = new PasswordResetToken();
            t.setUsuario(usuario);
            t.setTokenHash(TokenUtils.sha256(token));
            t.setCreadoEn(ahora);
            t.setExpiraEn(ahora.plus(Duration.ofMinutes(minutos)));
            t.setIp(RequestUtils.ipCliente());
            tokenRepository.save(t);

            String enlace = props.frontendUrl() + "/restablecer-password?token="
                    + URLEncoder.encode(token, StandardCharsets.UTF_8);
            eventos.publishEvent(new CorreoRecuperacionSolicitado(usuario.getEmail(), usuario.nombreCompleto(),
                    enlace, minutos));
            auditoria.registrar(AuditoriaService.Evento.builder()
                    .operacion(OperacionAuditoria.PASSWORD_RECUPERACION).entidad("usuarios")
                    .entidadId(usuario.getId()).usuarioId(usuario.getId()).username(usuario.getUsername()).build());
        });
    }

    @Transactional
    public void restablecer(String token, String nuevaPassword) {
        Instant ahora = Instant.now();
        PasswordResetToken t = tokenRepository.findByTokenHash(TokenUtils.sha256(token))
                .filter(x -> x.esValido(ahora))
                .orElseThrow(() -> new ReglaNegocioException("TOKEN_INVALIDO",
                        "El enlace de recuperación no es válido o ya expiró"));
        Usuario usuario = t.getUsuario();
        t.setUsadoEn(ahora);
        usuario.setPasswordHash(passwordEncoder.encode(nuevaPassword));
        usuario.setPasswordCambiadoEn(ahora);
        usuario.setDebeCambiarPassword(false);
        usuario.setIntentosFallidos(0);
        usuario.setBloqueado(false);
        sesionRepository.revocarTodas(usuario.getId(), "PASSWORD_RESTABLECIDA", ahora);
        auditoria.registrar(AuditoriaService.Evento.builder()
                .operacion(OperacionAuditoria.PASSWORD_CAMBIO).entidad("usuarios").entidadId(usuario.getId())
                .usuarioId(usuario.getId()).username(usuario.getUsername())
                .descripcion("Contraseña restablecida mediante enlace de recuperación").build());
    }
}
