package com.akira.parqueos.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akira.parqueos.support.IntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

class TicketIntegrationTest extends IntegrationTest {

    private String admin;
    private long parqueadero;
    private long auto;

    @BeforeEach
    void preparar() throws Exception {
        admin = tokenAdmin();
        parqueadero = crearParqueadero(admin, crearEmpresa(admin), 3);
        auto = tipoVehiculoId("AUTOMOVIL");
    }

    private MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder req) {
        return conToken(req, admin).header("X-Parqueadero-Id", parqueadero);
    }

    private void crearTarifa(String valorHora, int tolerancia) throws Exception {
        Map<String, Object> req = new HashMap<>(Map.of(
                "parqueaderoId", parqueadero, "tipoVehiculoId", auto, "nombre", "Hora " + valorHora,
                "toleranciaMinutos", tolerancia, "valorMinimo", "0",
                "detalles", List.of(Map.of("tipoRegla", "TRAMO", "orden", 0, "minutosDesde", 0,
                        "unidadMinutos", 60, "valorUnidad", valorHora, "redondeo", "ARRIBA"))));
        mvc.perform(jsonBody(conToken(post("/api/tarifas"), admin), req)).andExpect(status().isCreated());
    }

    private JsonNode ingresar(String placa) throws Exception {
        return leer(mvc.perform(jsonBody(en(post("/api/tickets/ingreso")),
                        Map.of("placa", placa, "tipoVehiculoId", auto)))
                .andExpect(status().isCreated())).get("ticket");
    }

    private int disponibles() {
        return jdbc.queryForObject("SELECT espacios_disponibles FROM parqueaderos WHERE id = ?", Integer.class,
                parqueadero);
    }

    @Test
    void ingresoGeneraNumeroGuardaTarifaYOcupaEspacio() throws Exception {
        crearTarifa("1.00", 0);
        JsonNode r = leer(mvc.perform(jsonBody(en(post("/api/tickets/ingreso")),
                        Map.of("placa", " pba 1234 ", "tipoVehiculoId", auto, "observaciones", "Rayón puerta")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ticket.numero").value("T-000001"))
                .andExpect(jsonPath("$.ticket.placa").value("PBA1234"))
                .andExpect(jsonPath("$.ticket.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.ticket.usuarioIngreso").value(ADMIN))
                .andExpect(jsonPath("$.encabezado.anchoMm").value(80))
                .andExpect(jsonPath("$.tarifa[0]").value("$1.00 por hora o fracción")));
        long id = r.get("ticket").get("id").asLong();
        assertThat(disponibles()).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM tickets_tarifas_snapshot WHERE ticket_id = ?",
                Integer.class, id)).isEqualTo(1);

        // La misma placa no puede ingresar dos veces
        mvc.perform(jsonBody(en(post("/api/tickets/ingreso")), Map.of("placa", "PBA1234", "tipoVehiculoId", auto)))
                .andExpect(status().isConflict());
    }

    @Test
    void validaTarifaVigenteYDisponibilidad() throws Exception {
        mvc.perform(jsonBody(en(post("/api/tickets/ingreso")), Map.of("placa", "AAA111", "tipoVehiculoId", auto)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("SIN_TARIFA_VIGENTE"));

        crearTarifa("1.00", 0);
        ingresar("AAA111");
        ingresar("AAA112");
        ingresar("AAA113");
        mvc.perform(jsonBody(en(post("/api/tickets/ingreso")), Map.of("placa", "AAA114", "tipoVehiculoId", auto)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("SIN_DISPONIBILIDAD"));
        assertThat(disponibles()).isZero();
    }

    @Test
    void laLiquidacionUsaLaTarifaDelIngresoAunqueLaTarifaCambie() throws Exception {
        crearTarifa("1.00", 0);
        long id = ingresar("PBC0001").get("id").asLong();
        jdbc.update("UPDATE tickets SET fecha_ingreso = now() - interval '150 minutes' WHERE id = ?", id);
        crearTarifa("5.00", 0);

        mvc.perform(en(get("/api/tickets/" + id + "/liquidacion")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutos").value(150))
                .andExpect(jsonPath("$.subtotal").value(3.00))
                .andExpect(jsonPath("$.total").value(3.00))
                .andExpect(jsonPath("$.lineas[0].unidades").value(3));

        // Con valor pendiente no se puede salir sin pagar
        mvc.perform(en(post("/api/tickets/" + id + "/salida")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("PAGO_REQUERIDO"));
    }

    @Test
    void aplicaDescuentosEnLaLiquidacion() throws Exception {
        crearTarifa("2.00", 0);
        long id = ingresar("PBD0001").get("id").asLong();
        jdbc.update("UPDATE tickets SET fecha_ingreso = now() - interval '90 minutes' WHERE id = ?", id);
        JsonNode d = leer(mvc.perform(jsonBody(conToken(post("/api/descuentos"), admin), Map.of(
                        "parqueaderoId", parqueadero, "codigo", "MITAD" + unico(), "nombre", "Mitad",
                        "tipo", "PORCENTAJE", "valor", 50, "requiereAutorizacion", false)))
                .andExpect(status().isCreated()));
        mvc.perform(en(get("/api/tickets/" + id + "/liquidacion").param("descuentoId", d.get("id").asString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(4.00))
                .andExpect(jsonPath("$.valorDescuento").value(2.00))
                .andExpect(jsonPath("$.total").value(2.00))
                .andExpect(jsonPath("$.descuento.codigo").value(d.get("codigo").asString()));
    }

    @Test
    void dentroDeLaToleranciaSaleSinPagarYLiberaElEspacio() throws Exception {
        crearTarifa("1.00", 15);
        long id = ingresar("PBE0001").get("id").asLong();
        assertThat(disponibles()).isEqualTo(2);
        mvc.perform(jsonBody(en(post("/api/tickets/" + id + "/salida")), Map.of("observaciones", "Solo dejó a alguien")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FINALIZADO"))
                .andExpect(jsonPath("$.valorTotal").value(0))
                .andExpect(jsonPath("$.usuarioSalida").value(ADMIN));
        assertThat(disponibles()).isEqualTo(3);
        // La placa puede volver a ingresar
        ingresar("PBE0001");
    }

    @Test
    void salidaAutorizadaRequierePermisoYQuedaAuditada() throws Exception {
        crearTarifa("1.00", 0);
        long id = ingresar("PBF0001").get("id").asLong();
        String operador = crearUsuario(admin, "OPERADOR", parqueadero, "Operador123");
        String tokenOperador = token(operador, "Operador123");

        mvc.perform(jsonBody(conToken(post("/api/tickets/" + id + "/salida-autorizada"), tokenOperador)
                        .header("X-Parqueadero-Id", parqueadero), Map.of("motivo", "Vehículo de emergencia")))
                .andExpect(status().isForbidden());

        mvc.perform(jsonBody(en(post("/api/tickets/" + id + "/salida-autorizada")),
                        Map.of("motivo", "Vehículo de emergencia")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FINALIZADO"))
                .andExpect(jsonPath("$.valorTotal").value(0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM auditoria WHERE operacion = 'SALIDA_AUTORIZADA' "
                + "AND entidad_id = ?", Integer.class, String.valueOf(id))).isEqualTo(1);
    }

    @Test
    void anulacionYBusquedaPorNumeroQrYPlaca() throws Exception {
        crearTarifa("1.00", 0);
        JsonNode t = ingresar("PBG0001");
        long id = t.get("id").asLong();

        mvc.perform(en(get("/api/tickets/buscar").param("codigo", t.get("codigoQr").asString())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(en(get("/api/tickets/buscar").param("codigo", "1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(en(get("/api/tickets/buscar").param("codigo", "pbg0001")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(en(get("/api/tickets").param("estado", "ACTIVO").param("q", "PBG")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(1));

        mvc.perform(jsonBody(en(post("/api/tickets/" + id + "/anular")), Map.of("motivo", "")))
                .andExpect(status().isBadRequest());
        mvc.perform(jsonBody(en(post("/api/tickets/" + id + "/anular")), Map.of("motivo", "Ingreso duplicado")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADO"))
                .andExpect(jsonPath("$.motivoAnulacion").value("Ingreso duplicado"));
        assertThat(disponibles()).isEqualTo(3);

        mvc.perform(jsonBody(en(post("/api/tickets/" + id + "/anular")), Map.of("motivo", "Otra vez")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TICKET_NO_ACTIVO"));
        mvc.perform(en(get("/api/tickets/ocupacion")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponibles").value(3))
                .andExpect(jsonPath("$.ticketsActivos").value(0));
    }
}
