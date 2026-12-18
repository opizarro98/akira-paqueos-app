package com.akira.parqueos.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akira.parqueos.support.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** Un usuario solo ve y opera los parqueaderos que tiene asignados. */
class AislamientoParqueaderosIntegrationTest extends IntegrationTest {

    private static final String PASSWORD = "Clave1234";

    private String admin;
    private long p1;
    private long p2;
    private String tokenAdminP1;

    @BeforeEach
    void preparar() throws Exception {
        admin = tokenAdmin();
        long empresa = crearEmpresa(admin);
        p1 = crearParqueadero(admin, empresa, 20);
        p2 = crearParqueadero(admin, empresa, 20);
        tokenAdminP1 = token(crearUsuario(admin, "ADMINISTRADOR", p1, PASSWORD), PASSWORD);
    }

    @Test
    void soloListaSusParqueaderos() throws Exception {
        JsonNode lista = leer(mvc.perform(conToken(get("/api/parqueaderos"), tokenAdminP1)).andExpect(status().isOk()));
        assertThat(lista.size()).isEqualTo(1);
        assertThat(lista.get(0).get("id").asLong()).isEqualTo(p1);
    }

    @Test
    void noPuedeConsultarNiModificarOtroParqueadero() throws Exception {
        mvc.perform(conToken(get("/api/parqueaderos/" + p2), tokenAdminP1)).andExpect(status().isForbidden());
        mvc.perform(conToken(get("/api/parqueaderos/" + p1), tokenAdminP1)).andExpect(status().isOk());
        mvc.perform(conToken(get("/api/tarifas").param("parqueaderoId", String.valueOf(p2)), tokenAdminP1))
                .andExpect(status().isForbidden());
        mvc.perform(jsonBody(conToken(put("/api/parqueaderos/" + p2 + "/configuracion"), tokenAdminP1), config()))
                .andExpect(status().isForbidden());
        mvc.perform(jsonBody(conToken(put("/api/parqueaderos/" + p1 + "/configuracion"), tokenAdminP1), config()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketAnchoMm").value(58));
    }

    @Test
    void elEncabezadoDeParqueaderoAjenoEsRechazado() throws Exception {
        mvc.perform(conToken(get("/api/auth/me"), tokenAdminP1).header("X-Parqueadero-Id", p2))
                .andExpect(status().isForbidden());
        mvc.perform(conToken(get("/api/auth/me"), tokenAdminP1).header("X-Parqueadero-Id", p1))
                .andExpect(status().isOk());
    }

    @Test
    void noPuedeAsignarRolesFueraDeSuAlcanceNiRolesGlobales() throws Exception {
        Map<String, Object> enOtroParqueadero = usuarioConRol(rolId("CAJERO"), p2);
        mvc.perform(jsonBody(conToken(post("/api/usuarios"), tokenAdminP1), enOtroParqueadero))
                .andExpect(status().isForbidden());

        Map<String, Object> superAdmin = usuarioConRol(rolId("SUPER_ADMIN"), null);
        mvc.perform(jsonBody(conToken(post("/api/usuarios"), tokenAdminP1), superAdmin))
                .andExpect(status().isForbidden());

        mvc.perform(jsonBody(conToken(post("/api/usuarios"), tokenAdminP1), usuarioConRol(rolId("CAJERO"), p1)))
                .andExpect(status().isCreated());
    }

    @Test
    void soloVeUsuariosDeSusParqueaderos() throws Exception {
        String enP2 = crearUsuario(admin, "OPERADOR", p2, PASSWORD);
        JsonNode pagina = leer(mvc.perform(conToken(get("/api/usuarios").param("q", enP2), tokenAdminP1))
                .andExpect(status().isOk()));
        assertThat(pagina.get("totalElementos").asLong()).isZero();

        Long id = jdbc.queryForObject("SELECT id FROM usuarios WHERE username = ?", Long.class, enP2);
        mvc.perform(conToken(get("/api/usuarios/" + id), tokenAdminP1)).andExpect(status().isForbidden());
    }

    @Test
    void unOperadorNoPuedeGestionarTarifasNiCrearParqueaderos() throws Exception {
        String operador = token(crearUsuario(admin, "OPERADOR", p1, PASSWORD), PASSWORD);
        mvc.perform(jsonBody(conToken(post("/api/tarifas"), operador), Map.of(
                        "parqueaderoId", p1, "tipoVehiculoId", tipoVehiculoId("AUTOMOVIL"), "nombre", "X",
                        "toleranciaMinutos", 0, "valorMinimo", 0, "detalles", List.of(Map.of(
                        "tipoRegla", "TRAMO", "minutosDesde", 0, "unidadMinutos", 60, "valorUnidad", 1)))))
                .andExpect(status().isForbidden());
        mvc.perform(jsonBody(conToken(post("/api/parqueaderos"), tokenAdminP1), Map.of(
                        "empresaId", 1, "codigo", "X1", "nombreComercial", "X", "direccion", "X", "capacidadTotal", 5)))
                .andExpect(status().isForbidden());
    }

    private Map<String, Object> usuarioConRol(long rolId, Long parqueaderoId) {
        String username = "u" + unico();
        Map<String, Object> asignacion = parqueaderoId == null
                ? Map.of("rolId", rolId)
                : Map.of("rolId", rolId, "parqueaderoId", parqueaderoId);
        return Map.of("username", username, "email", username + "@test.local", "nombres", "N", "apellidos", "A",
                "password", PASSWORD, "roles", List.of(asignacion));
    }

    private static Map<String, Object> config() {
        return Map.ofEntries(
                Map.entry("abierto24h", true), Map.entry("toleranciaSalidaMin", 15),
                Map.entry("prefijoTicket", "T"), Map.entry("prefijoComprobante", "C"), Map.entry("moneda", "USD"),
                Map.entry("ticketAnchoMm", 58), Map.entry("ticketMostrarLogo", true),
                Map.entry("ticketMostrarQr", true), Map.entry("ticketMostrarBarras", false));
    }
}
