package com.akira.parqueos.auth.service;

import com.akira.parqueos.config.AppProperties;
import com.akira.parqueos.common.util.TokenUtils;
import com.akira.parqueos.common.web.RequestUtils;
import com.akira.parqueos.usuario.domain.SesionUsuario;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.repository.SesionUsuarioRepository;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creación y rotación de sesiones (refresh tokens opacos; en BD solo su hash). */
@Service
@RequiredArgsConstructor
public class SesionService {

    private final SesionUsuarioRepository repository;
    private final AppProperties props;

    public record SesionCreada(SesionUsuario sesion, String refreshToken) {
    }

    @Transactional
    public SesionCreada crear(Usuario usuario) {
        String token = TokenUtils.generarToken();
        Instant ahora = Instant.now();
        SesionUsuario s = new SesionUsuario();
        s.setUsuario(usuario);
        s.setRefreshTokenHash(TokenUtils.sha256(token));
        s.setIp(RequestUtils.ipCliente());
        s.setUserAgent(RequestUtils.userAgent());
        s.setCreadoEn(ahora);
        s.setUltimoUso(ahora);
        s.setExpiraEn(ahora.plus(Duration.ofDays(props.jwt().refreshTokenDays())));
        repository.save(s);
        return new SesionCreada(s, token);
    }

    /** Emite un nuevo refresh token para la sesión; el anterior deja de ser válido. */
    @Transactional
    public String rotar(SesionUsuario sesion) {
        String token = TokenUtils.generarToken();
        sesion.setRefreshTokenHash(TokenUtils.sha256(token));
        sesion.setUltimoUso(Instant.now());
        sesion.setIp(RequestUtils.ipCliente());
        return token;
    }
}
