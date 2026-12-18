package com.akira.parqueos.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.akira.parqueos.config.AppProperties;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRETO = "dGVzdC1zZWNyZXQtcGFyYS1wcnVlYmFzLWRlLWludGVncmFjaW9uLTI1Ni1iaXRz";
    private static final String OTRO = "b3Ryby1zZWNyZXRvLWRpc3RpbnRvLXBhcmEtcHJ1ZWJhcy0yNTYtYml0cy14eHg=";

    private static JwtService servicio(String secreto, int minutos) {
        return new JwtService(new AppProperties(new AppProperties.Jwt(secreto, minutos, 7), null, null, null));
    }

    @Test
    void generaYValidaUnToken() {
        JwtService jwt = servicio(SECRETO, 30);
        String token = jwt.generarAccessToken(5L, "ana", 9L);
        JwtService.TokenAcceso t = jwt.validar(token).orElseThrow();
        assertThat(t.usuarioId()).isEqualTo(5L);
        assertThat(t.username()).isEqualTo("ana");
        assertThat(t.sesionId()).isEqualTo(9L);
    }

    @Test
    void rechazaTokensFirmadosConOtraClaveOExpirados() {
        String ajeno = servicio(OTRO, 30).generarAccessToken(1L, "x", 1L);
        assertThat(servicio(SECRETO, 30).validar(ajeno)).isEmpty();

        JwtService expira = servicio(SECRETO, -1);
        assertThat(expira.validar(expira.generarAccessToken(1L, "x", 1L))).isEmpty();
        assertThat(servicio(SECRETO, 30).validar("basura")).isEmpty();
    }

    @Test
    void exigeUnSecretoDeAlMenos256Bits() {
        assertThatThrownBy(() -> servicio("", 30)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> servicio("Y29ydG8=", 30)).isInstanceOf(IllegalStateException.class);
    }
}
