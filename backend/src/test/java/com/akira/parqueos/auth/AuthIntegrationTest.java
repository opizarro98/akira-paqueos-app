package com.akira.parqueos.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akira.parqueos.support.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class AuthIntegrationTest extends IntegrationTest {

    private static final String PASSWORD = "Clave1234";

    @Test
    void elAdminInicialPuedeIngresarYConsultarSuPerfil() throws Exception {
        JsonNode login = login(ADMIN, ADMIN_PASSWORD);
        assertThat(login.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(login.get("usuario").get("superAdmin").asBoolean()).isTrue();

        mvc.perform(conToken(get("/api/auth/me"), login.get("accessToken").asString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(ADMIN))
                .andExpect(jsonPath("$.rolesGlobales[0]").value("SUPER_ADMIN"));
    }

    @Test
    void sinTokenSeResponde401() throws Exception {
        mvc.perform(get("/api/parqueaderos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("No autenticado"));
        mvc.perform(get("/api/parqueaderos").header("Authorization", "Bearer token.invalido.x"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void credencialesIncorrectasDevuelven401YBloqueanTrasCincoIntentos() throws Exception {
        String admin = tokenAdmin();
        long parq = crearParqueadero(admin, crearEmpresa(admin), 10);
        String usuario = crearUsuario(admin, "OPERADOR", parq, PASSWORD);

        for (int i = 0; i < 5; i++) {
            mvc.perform(jsonBody(post("/api/auth/login"), Map.of("login", usuario, "password", "incorrecta1")))
                    .andExpect(status().isUnauthorized());
        }
        // Con la contraseña correcta, ya está bloqueado
        mvc.perform(jsonBody(post("/api/auth/login"), Map.of("login", usuario, "password", PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("bloqueado")));

        Integer fallidos = jdbc.queryForObject(
                "SELECT count(*) FROM auditoria WHERE username = ? AND operacion = 'LOGIN_FALLIDO'", Integer.class, usuario);
        assertThat(fallidos).isGreaterThanOrEqualTo(5);

        // El administrador lo desbloquea
        Long id = jdbc.queryForObject("SELECT id FROM usuarios WHERE username = ?", Long.class, usuario);
        mvc.perform(conToken(post("/api/usuarios/" + id + "/desbloquear"), admin)).andExpect(status().isOk());
        login(usuario, PASSWORD);
    }

    @Test
    void elRefreshTokenRotaYElAnteriorDejaDeServir() throws Exception {
        JsonNode login = login(ADMIN, ADMIN_PASSWORD);
        String refresh1 = login.get("refreshToken").asString();

        JsonNode renovado = leer(mvc.perform(jsonBody(post("/api/auth/refresh"), Map.of("refreshToken", refresh1)))
                .andExpect(status().isOk()));
        String refresh2 = renovado.get("refreshToken").asString();
        assertThat(refresh2).isNotEqualTo(refresh1);

        mvc.perform(jsonBody(post("/api/auth/refresh"), Map.of("refreshToken", refresh1)))
                .andExpect(status().isUnauthorized());
        mvc.perform(jsonBody(post("/api/auth/refresh"), Map.of("refreshToken", refresh2)))
                .andExpect(status().isOk());
    }

    @Test
    void elLogoutInvalidaElTokenDeAccesoInmediatamente() throws Exception {
        String token = tokenAdmin();
        mvc.perform(conToken(get("/api/auth/me"), token)).andExpect(status().isOk());
        mvc.perform(conToken(post("/api/auth/logout"), token)).andExpect(status().isNoContent());
        mvc.perform(conToken(get("/api/auth/me"), token)).andExpect(status().isUnauthorized());
    }

    @Test
    void cambiarPasswordExigeLaActualYCumplirLaPolitica() throws Exception {
        String admin = tokenAdmin();
        long parq = crearParqueadero(admin, crearEmpresa(admin), 10);
        String usuario = crearUsuario(admin, "CAJERO", parq, PASSWORD);
        String token = token(usuario, PASSWORD);

        mvc.perform(jsonBody(conToken(post("/api/auth/password/cambiar"), token),
                        Map.of("passwordActual", "otra12345", "nuevaPassword", "Nueva12345")))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(jsonBody(conToken(post("/api/auth/password/cambiar"), token),
                        Map.of("passwordActual", PASSWORD, "nuevaPassword", "corta")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nuevaPassword").exists());
        mvc.perform(jsonBody(conToken(post("/api/auth/password/cambiar"), token),
                        Map.of("passwordActual", PASSWORD, "nuevaPassword", "Nueva12345")))
                .andExpect(status().isNoContent());
        login(usuario, "Nueva12345");
    }

    @Test
    void recuperacionDePasswordNoRevelaSiElCorreoExisteYRechazaTokensInvalidos() throws Exception {
        mvc.perform(jsonBody(post("/api/auth/password/olvido"), Map.of("email", "noexiste@test.local")))
                .andExpect(status().isAccepted());
        mvc.perform(jsonBody(post("/api/auth/password/olvido"), Map.of("email", "admin@test.local")))
                .andExpect(status().isAccepted());
        mvc.perform(jsonBody(post("/api/auth/password/restablecer"),
                        Map.of("token", "token-falso", "nuevaPassword", "Nueva12345")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TOKEN_INVALIDO"));
    }
}
