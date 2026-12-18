package com.akira.parqueos.tarifa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akira.parqueos.support.IntegrationTest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class TarifaIntegrationTest extends IntegrationTest {

    private String admin;
    private long parqueadero;
    private long auto;

    @BeforeEach
    void preparar() throws Exception {
        admin = tokenAdmin();
        parqueadero = crearParqueadero(admin, crearEmpresa(admin), 50);
        auto = tipoVehiculoId("AUTOMOVIL");
    }

    @Test
    void unaNuevaTarifaCierraLaVigenciaDeLaAnterior() throws Exception {
        Instant ayer = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        JsonNode t1 = leer(mvc.perform(jsonBody(conToken(post("/api/tarifas"), admin), tarifa("Base", "1.00", ayer)))
                .andExpect(status().isCreated()));
        JsonNode t2 = leer(mvc.perform(jsonBody(conToken(post("/api/tarifas"), admin), tarifa("Nueva", "1.50", null)))
                .andExpect(status().isCreated()));

        mvc.perform(conToken(get("/api/tarifas/" + t1.get("id").asLong()), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vigente").value(false))
                .andExpect(jsonPath("$.vigenteHasta").isNotEmpty());

        mvc.perform(conToken(get("/api/tarifas/vigente")
                        .param("parqueaderoId", String.valueOf(parqueadero))
                        .param("tipoVehiculoId", String.valueOf(auto)), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(t2.get("id").asLong()))
                .andExpect(jsonPath("$.detalles[0].valorUnidad").value(1.50));
    }

    @Test
    void rechazaTramosNoContiguos() throws Exception {
        Map<String, Object> req = tarifa("Mal", "1.00", null);
        req.put("detalles", List.of(
                tramo(0, 60, 60, "1.00"),
                tramo(90, null, 15, "0.25")));
        mvc.perform(jsonBody(conToken(post("/api/tarifas"), admin), req))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TRAMOS_NO_CONTIGUOS"));
    }

    @Test
    void unaTarifaUsadaEnTicketsNoPermiteCambiarSusReglas() throws Exception {
        JsonNode t = leer(mvc.perform(jsonBody(conToken(post("/api/tarifas"), admin), tarifa("Base", "1.00", null)))
                .andExpect(status().isCreated()));
        long tarifaId = t.get("id").asLong();
        Long usuario = jdbc.queryForObject("SELECT id FROM usuarios WHERE username = 'admin'", Long.class);
        jdbc.update("""
                INSERT INTO tickets (parqueadero_id, numero, placa, tipo_vehiculo_id, tarifa_id, usuario_ingreso_id)
                VALUES (?, ?, 'PBA1234', ?, ?, ?)""", parqueadero, "T-" + unico(), auto, tarifaId, usuario);

        mvc.perform(jsonBody(conToken(put("/api/tarifas/" + tarifaId), admin), tarifa("Base", "2.00", null)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TARIFA_EN_USO"));

        Map<String, Object> soloNombre = tarifa("Base renombrada", "1.00", null);
        soloNombre.put("vigenteDesde", t.get("vigenteDesde").asString());
        mvc.perform(jsonBody(conToken(put("/api/tarifas/" + tarifaId), admin), soloNombre))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Base renombrada"))
                .andExpect(jsonPath("$.enUso").value(true));
    }

    @Test
    void lasOperacionesQuedanAuditadas() throws Exception {
        JsonNode t = leer(mvc.perform(jsonBody(conToken(post("/api/tarifas"), admin), tarifa("Base", "1.00", null)))
                .andExpect(status().isCreated()));
        JsonNode pagina = leer(mvc.perform(conToken(get("/api/auditoria")
                        .param("entidad", "tarifas").param("operacion", "CAMBIO_TARIFA")
                        .param("parqueaderoId", String.valueOf(parqueadero)), admin))
                .andExpect(status().isOk()));
        assertThat(pagina.get("contenido").valueStream()
                .anyMatch(a -> a.get("entidadId").asString().equals(t.get("id").asString()))).isTrue();
    }

    private Map<String, Object> tarifa(String nombre, String valorHora, Instant desde) {
        Map<String, Object> m = new HashMap<>();
        m.put("parqueaderoId", parqueadero);
        m.put("tipoVehiculoId", auto);
        m.put("nombre", nombre);
        m.put("toleranciaMinutos", 5);
        m.put("valorMinimo", "0.50");
        m.put("detalles", List.of(tramo(0, null, 60, valorHora)));
        if (desde != null) {
            m.put("vigenteDesde", desde.toString());
        }
        return m;
    }

    private static Map<String, Object> tramo(int desde, Integer hasta, int unidad, String valor) {
        Map<String, Object> m = new HashMap<>();
        m.put("tipoRegla", "TRAMO");
        m.put("minutosDesde", desde);
        m.put("minutosHasta", hasta);
        m.put("unidadMinutos", unidad);
        m.put("valorUnidad", valor);
        m.put("redondeo", "ARRIBA");
        return m;
    }
}
