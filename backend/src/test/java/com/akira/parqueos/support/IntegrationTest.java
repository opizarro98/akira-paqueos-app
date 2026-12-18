package com.akira.parqueos.support;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akira.parqueos.TestcontainersConfiguration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Base de pruebas de integración: PostgreSQL real (Testcontainers) + MockMvc con seguridad. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

    protected static final String ADMIN = "admin";
    protected static final String ADMIN_PASSWORD = "Admin12345";
    private static final AtomicInteger SECUENCIA = new AtomicInteger();

    @Autowired
    protected WebApplicationContext context;
    @Autowired
    protected JsonMapper json;
    @Autowired
    protected JdbcTemplate jdbc;

    protected MockMvc mvc;

    @BeforeEach
    void configurarMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    /** Sufijo único por prueba (los datos se confirman en la BD compartida). */
    protected static String unico() {
        return System.nanoTime() % 100000 + "" + SECUENCIA.incrementAndGet();
    }

    protected JsonNode login(String usuario, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("login", usuario, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    protected String token(String usuario, String password) throws Exception {
        return login(usuario, password).get("accessToken").asString();
    }

    protected String tokenAdmin() throws Exception {
        return token(ADMIN, ADMIN_PASSWORD);
    }

    protected MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder req, String token) {
        return req.header("Authorization", "Bearer " + token);
    }

    protected MockHttpServletRequestBuilder jsonBody(MockHttpServletRequestBuilder req, Object body) {
        return req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    protected JsonNode leer(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    protected long crearEmpresa(String token) throws Exception {
        String ruc = "09" + String.format("%011d", Math.abs(System.nanoTime()) % 100000000000L);
        JsonNode e = leer(mvc.perform(jsonBody(conToken(post("/api/empresas"), token), Map.of(
                "razonSocial", "Empresa " + ruc, "nombreComercial", "Parqueos " + ruc, "ruc", ruc)))
                .andExpect(status().isCreated()));
        return e.get("id").asLong();
    }

    protected long crearParqueadero(String token, long empresaId, int capacidad) throws Exception {
        JsonNode p = leer(mvc.perform(jsonBody(conToken(post("/api/parqueaderos"), token), Map.of(
                "empresaId", empresaId, "codigo", "P" + unico(), "nombreComercial", "Parqueadero " + unico(),
                "direccion", "Av. Principal", "capacidadTotal", capacidad)))
                .andExpect(status().isCreated()));
        return p.get("id").asLong();
    }

    protected long rolId(String codigo) {
        return jdbc.queryForObject("SELECT id FROM roles WHERE codigo = ?", Long.class, codigo);
    }

    protected long tipoVehiculoId(String codigo) {
        return jdbc.queryForObject("SELECT id FROM tipos_vehiculo WHERE codigo = ?", Long.class, codigo);
    }

    /** Crea un usuario con un rol en un parqueadero y devuelve su username. */
    protected String crearUsuario(String token, String rol, long parqueaderoId, String password) throws Exception {
        String username = "u" + unico();
        mvc.perform(jsonBody(conToken(post("/api/usuarios"), token), Map.of(
                        "username", username, "email", username + "@test.local", "nombres", "Test",
                        "apellidos", "Usuario", "password", password,
                        "roles", List.of(Map.of("rolId", rolId(rol), "parqueaderoId", parqueaderoId)))))
                .andExpect(status().isCreated());
        return username;
    }
}
