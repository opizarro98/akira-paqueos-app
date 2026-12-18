package com.akira.parqueos.caja;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.akira.parqueos.support.IntegrationTest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

class CajaPagoIntegrationTest extends IntegrationTest {

    private String admin;
    private long parqueadero;
    private long auto;
    private long efectivo;
    private long tarjeta;

    @BeforeEach
    void preparar() throws Exception {
        admin = tokenAdmin();
        parqueadero = crearParqueadero(admin, crearEmpresa(admin), 10);
        auto = tipoVehiculoId("AUTOMOVIL");
        efectivo = jdbc.queryForObject("SELECT id FROM metodos_pago WHERE codigo = 'EFECTIVO'", Long.class);
        tarjeta = jdbc.queryForObject("SELECT id FROM metodos_pago WHERE codigo = 'TARJETA'", Long.class);
        Map<String, Object> tarifa = new HashMap<>(Map.of(
                "parqueaderoId", parqueadero, "tipoVehiculoId", auto, "nombre", "Hora", "toleranciaMinutos", 0,
                "valorMinimo", "0", "detalles", List.of(Map.of("tipoRegla", "TRAMO", "orden", 0, "minutosDesde", 0,
                        "unidadMinutos", 60, "valorUnidad", "1.00", "redondeo", "ARRIBA"))));
        mvc.perform(jsonBody(conToken(post("/api/tarifas"), admin), tarifa)).andExpect(status().isCreated());
    }

    // ------------------------------------------------------------------ auxiliares

    private MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder req, String token) {
        return conToken(req, token).header("X-Parqueadero-Id", parqueadero);
    }

    /** Ingresa un vehículo con la hora de ingreso desplazada: cada hora o fracción cuesta $1. */
    private long ticket(String placa, int minutosAtras) throws Exception {
        long id = leer(mvc.perform(jsonBody(en(post("/api/tickets/ingreso"), admin),
                        Map.of("placa", placa, "tipoVehiculoId", auto)))
                .andExpect(status().isCreated())).get("ticket").get("id").asLong();
        jdbc.update("UPDATE tickets SET fecha_ingreso = now() - make_interval(mins => ?) WHERE id = ?", minutosAtras, id);
        return id;
    }

    private void abrirCaja(String token, String monto) throws Exception {
        mvc.perform(jsonBody(en(post("/api/cajas/apertura"), token), Map.of("montoInicial", monto)))
                .andExpect(status().isCreated());
    }

    private ResultActions pagar(String token, Map<String, Object> pago) throws Exception {
        Map<String, Object> body = new HashMap<>(pago);
        body.putIfAbsent("idempotencyKey", UUID.randomUUID().toString());
        return mvc.perform(jsonBody(en(post("/api/pagos"), token), body));
    }

    private static Map<String, Object> forma(long metodo, String monto, String recibido, String referencia) {
        Map<String, Object> f = new HashMap<>(Map.of("metodoPagoId", metodo, "monto", monto));
        if (recibido != null) {
            f.put("montoRecibido", recibido);
        }
        if (referencia != null) {
            f.put("referencia", referencia);
        }
        return f;
    }

    private JsonNode cajaActual(String token) throws Exception {
        return leer(mvc.perform(en(get("/api/cajas/actual"), token)).andExpect(status().isOk()));
    }

    private static Map<String, Object> autorizacion(String usuario, String password) {
        return Map.of("usuario", usuario, "password", password);
    }

    private int disponibles() {
        return jdbc.queryForObject("SELECT espacios_disponibles FROM parqueaderos WHERE id = ?", Integer.class,
                parqueadero);
    }

    // ------------------------------------------------------------------ pruebas

    @Test
    void cobroEnEfectivoCalculaVueltoFinalizaElTicketYEsIdempotente() throws Exception {
        long id = ticket("PCA0001", 150);

        pagar(admin, Map.of("ticketId", id, "detalles", List.of(forma(efectivo, "3.00", "5.00", null))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CAJA_NO_ABIERTA"));

        mvc.perform(en(get("/api/cajas/actual"), admin)).andExpect(status().isNoContent());
        abrirCaja(admin, "20.00");
        mvc.perform(jsonBody(en(post("/api/cajas/apertura"), admin), Map.of("montoInicial", "5")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CAJA_YA_ABIERTA"));

        pagar(admin, Map.of("ticketId", id, "detalles", List.of(forma(efectivo, "2.00", "5.00", null))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("MONTO_NO_COINCIDE"));
        pagar(admin, Map.of("ticketId", id, "detalles", List.of(forma(efectivo, "3.00", "2.00", null))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("MONTO_INSUFICIENTE"));

        String clave = UUID.randomUUID().toString();
        Map<String, Object> pago = Map.of("ticketId", id, "idempotencyKey", clave,
                "detalles", List.of(forma(efectivo, "3.00", "5.00", null)));
        JsonNode comprobante = leer(pagar(admin, pago)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.numeroComprobante").value("C-000001"))
                .andExpect(jsonPath("$.pago.total").value(3.00))
                .andExpect(jsonPath("$.pago.totalRecibido").value(5.00))
                .andExpect(jsonPath("$.pago.vuelto").value(2.00))
                .andExpect(jsonPath("$.pago.cajaNumero").value("CJ-000001"))
                .andExpect(jsonPath("$.ticket.estado").value("FINALIZADO"))
                .andExpect(jsonPath("$.ticket.valorTotal").value(3.00))
                .andExpect(jsonPath("$.encabezado.moneda").value("USD")));
        assertThat(disponibles()).isEqualTo(10);

        // Reintento con la misma clave: devuelve el mismo pago, no cobra dos veces
        pagar(admin, pago).andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.id").value(comprobante.get("pago").get("id").asLong()));
        pagar(admin, Map.of("ticketId", id, "detalles", List.of(forma(efectivo, "3.00", null, null))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TICKET_NO_ACTIVO"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pagos WHERE ticket_id = ?", Integer.class, id))
                .isEqualTo(1);

        JsonNode caja = cajaActual(admin);
        assertThat(caja.get("resumen").get("totalEfectivo").decimalValue()).isEqualByComparingTo("3.00");
        assertThat(caja.get("resumen").get("saldoEsperado").decimalValue()).isEqualByComparingTo("23.00");
        assertThat(caja.get("resumen").get("cantidadPagos").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM auditoria WHERE operacion = 'REGISTRO_PAGO' "
                + "AND entidad_id = ?", Integer.class, comprobante.get("pago").get("id").asString())).isEqualTo(1);
    }

    @Test
    void cobrosConcurrentesDelMismoTicketRegistranUnSoloPago() throws Exception {
        long id = ticket("PCB0001", 30);
        abrirCaja(admin, "0");
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Callable<Integer>> tareas = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tareas.add(() -> pagar(admin, Map.of("ticketId", id,
                    "detalles", List.of(forma(efectivo, "1.00", "1.00", null))))
                    .andReturn().getResponse().getStatus());
        }
        List<Integer> estados = new ArrayList<>();
        for (Future<Integer> f : pool.invokeAll(tareas)) {
            estados.add(f.get());
        }
        pool.shutdown();
        assertThat(estados).filteredOn(s -> s == 201).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM pagos WHERE ticket_id = ?", Integer.class, id))
                .isEqualTo(1);
        assertThat(cajaActual(admin).get("resumen").get("saldoEsperado").decimalValue()).isEqualByComparingTo("1.00");
    }

    @Test
    void totalesPorMetodoRetirosYCierreConArqueo() throws Exception {
        abrirCaja(admin, "10.00");
        long t1 = ticket("PCC0001", 90);
        pagar(admin, Map.of("ticketId", t1, "detalles", List.of(forma(tarjeta, "2.00", null, null))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("REFERENCIA_REQUERIDA"));
        pagar(admin, Map.of("ticketId", t1, "detalles", List.of(forma(tarjeta, "2.00", null, "AUT-778"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.detalles[0].referencia").value("AUT-778"))
                .andExpect(jsonPath("$.pago.vuelto").value(0));
        long t2 = ticket("PCC0002", 20);
        pagar(admin, Map.of("ticketId", t2, "detalles", List.of(forma(efectivo, "1.00", null, null))))
                .andExpect(status().isCreated());

        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), admin),
                        Map.of("tipo", "RETIRO", "monto", "100", "concepto", "Depósito")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EFECTIVO_INSUFICIENTE"));
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), admin),
                        Map.of("tipo", "RETIRO", "monto", "5", "concepto", "Depósito bancario")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.naturaleza").value("SALIDA"));
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), admin),
                        Map.of("tipo", "INGRESO_COBRO", "monto", "5", "concepto", "Trampa")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TIPO_MOVIMIENTO_INVALIDO"));

        JsonNode resumen = cajaActual(admin).get("resumen");
        assertThat(resumen.get("totalTarjeta").decimalValue()).isEqualByComparingTo("2.00");
        assertThat(resumen.get("totalEfectivo").decimalValue()).isEqualByComparingTo("1.00");
        assertThat(resumen.get("totalCobrado").decimalValue()).isEqualByComparingTo("3.00");
        assertThat(resumen.get("totalRetiros").decimalValue()).isEqualByComparingTo("5.00");
        // 10 inicial + 1 efectivo - 5 retiro (la tarjeta no entra al cajón)
        assertThat(resumen.get("saldoEsperado").decimalValue()).isEqualByComparingTo("6.00");

        mvc.perform(jsonBody(en(post("/api/cajas/cierre"), admin),
                        Map.of("saldoDeclarado", "6.00", "detalleArqueo", Map.of("5", 1, "0.50", 1))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("ARQUEO_INCONSISTENTE"));
        mvc.perform(jsonBody(en(post("/api/cajas/cierre"), admin),
                        Map.of("saldoDeclarado", "6.00", "detalleArqueo", Map.of("5", 1, "1", 1, "20", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caja.estado").value("CERRADA"))
                .andExpect(jsonPath("$.cierre.saldoEsperado").value(6.00))
                .andExpect(jsonPath("$.cierre.diferencia").value(0))
                .andExpect(jsonPath("$.cierre.totalTarjeta").value(2.00))
                .andExpect(jsonPath("$.cierre.cantidadTickets").value(2))
                .andExpect(jsonPath("$.cierre.detalleArqueo.5").value(1));

        mvc.perform(en(get("/api/cajas/actual"), admin)).andExpect(status().isNoContent());
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), admin),
                        Map.of("tipo", "EGRESO", "monto", "1", "concepto", "Tarde")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("CAJA_NO_ABIERTA"));
        mvc.perform(en(get("/api/cajas").param("estado", "CERRADA"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.contenido[0].saldoDeclarado").value(6.00));
    }

    @Test
    void elCajeroNecesitaAutorizacionParaAjustesDescuentosYDescuadres() throws Exception {
        String cajero = crearUsuario(admin, "CAJERO", parqueadero, "Cajero12345");
        String supervisor = crearUsuario(admin, "SUPERVISOR", parqueadero, "Superv12345");
        String tCajero = token(cajero, "Cajero12345");
        abrirCaja(tCajero, "0");

        Map<String, Object> ajuste = new HashMap<>(Map.of("tipo", "AJUSTE", "naturaleza", "ENTRADA", "monto", "5",
                "concepto", "Sobrante del turno anterior"));
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), tCajero), ajuste))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("AUTORIZACION_REQUERIDA"));
        ajuste.put("autorizacion", autorizacion(supervisor, "incorrecta"));
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), tCajero), ajuste))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("AUTORIZACION_INVALIDA"));
        ajuste.put("autorizacion", autorizacion(cajero, "Cajero12345"));
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), tCajero), ajuste))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("AUTORIZACION_INVALIDA"));
        ajuste.put("autorizacion", autorizacion(supervisor, "Superv12345"));
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), tCajero), ajuste))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autorizadoPor").value(supervisor));

        // Descuento que requiere autorización
        long descuento = leer(mvc.perform(jsonBody(conToken(post("/api/descuentos"), admin), Map.of(
                        "parqueaderoId", parqueadero, "codigo", "VIP" + unico(), "nombre", "Cortesía",
                        "tipo", "PORCENTAJE", "valor", 100, "requiereAutorizacion", true)))
                .andExpect(status().isCreated())).get("id").asLong();
        long t = ticket("PCD0001", 70);
        pagar(tCajero, Map.of("ticketId", t, "descuentoId", descuento, "detalles", List.of()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("AUTORIZACION_REQUERIDA"));
        pagar(tCajero, Map.of("ticketId", t, "descuentoId", descuento, "detalles", List.of(),
                "autorizacion", autorizacion(supervisor, "Superv12345")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago.subtotal").value(2.00))
                .andExpect(jsonPath("$.pago.total").value(0))
                .andExpect(jsonPath("$.pago.descuentoAutorizadoPor").value(supervisor))
                .andExpect(jsonPath("$.ticket.estado").value("FINALIZADO"));

        // Cierre con faltante de $1: exige explicación y supervisor (tolerancia 0)
        Map<String, Object> cierre = new HashMap<>(Map.of("saldoDeclarado", "4.00"));
        mvc.perform(jsonBody(en(post("/api/cajas/cierre"), tCajero), cierre))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("OBSERVACION_REQUERIDA"));
        cierre.put("observaciones", "Faltante por cambio mal entregado");
        mvc.perform(jsonBody(en(post("/api/cajas/cierre"), tCajero), cierre))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("AUTORIZACION_REQUERIDA"));
        cierre.put("autorizacion", autorizacion(supervisor, "Superv12345"));
        mvc.perform(jsonBody(en(post("/api/cajas/cierre"), tCajero), cierre))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cierre.diferencia").value(-1.00))
                .andExpect(jsonPath("$.cierre.supervisadoPor").value(supervisor));

        // El cajero solo ve sus cajas; el supervisor ve todas
        String tSupervisor = token(supervisor, "Superv12345");
        mvc.perform(en(get("/api/cajas"), tSupervisor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
        abrirCaja(admin, "0");
        mvc.perform(en(get("/api/cajas"), tCajero)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1));
        mvc.perform(en(get("/api/cajas"), tSupervisor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(2));
    }

    @Test
    void anularUnPagoYRevertirUnMovimientoCorrigenLaCaja() throws Exception {
        abrirCaja(admin, "0");
        long t = ticket("PCE0001", 150);
        long pago = leer(pagar(admin, Map.of("ticketId", t, "detalles", List.of(forma(efectivo, "3.00", null, null))))
                .andExpect(status().isCreated())).get("pago").get("id").asLong();

        mvc.perform(jsonBody(en(post("/api/pagos/" + pago + "/anular"), admin), Map.of("motivo", "Cobro duplicado")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADO"))
                .andExpect(jsonPath("$.anuladoPor").value(ADMIN));
        mvc.perform(jsonBody(en(post("/api/pagos/" + pago + "/anular"), admin), Map.of("motivo", "Otra vez")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("PAGO_ANULADO"));

        JsonNode resumen = cajaActual(admin).get("resumen");
        assertThat(resumen.get("totalEfectivo").decimalValue()).isEqualByComparingTo("0");
        assertThat(resumen.get("saldoEsperado").decimalValue()).isEqualByComparingTo("0");
        assertThat(resumen.get("cantidadPagos").asInt()).isZero();

        long ingreso = leer(mvc.perform(jsonBody(en(post("/api/cajas/movimientos"), admin),
                        Map.of("tipo", "INGRESO_MANUAL", "monto", "10", "concepto", "Fondo de cambio")))
                .andExpect(status().isCreated())).get("id").asLong();
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos/" + ingreso + "/reverso"), admin),
                        Map.of("motivo", "Registrado por error")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("REVERSO"))
                .andExpect(jsonPath("$.naturaleza").value("SALIDA"));
        mvc.perform(jsonBody(en(post("/api/cajas/movimientos/" + ingreso + "/reverso"), admin),
                        Map.of("motivo", "Registrado por error")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("MOVIMIENTO_YA_REVERTIDO"));

        JsonNode movimientos = leer(mvc.perform(en(get("/api/cajas/movimientos"), admin)).andExpect(status().isOk()));
        assertThat(movimientos).hasSize(4);
        assertThat(movimientos.get(0).get("tipo").asString()).isEqualTo("INGRESO_COBRO");
        assertThat(movimientos.get(0).get("revertido").asBoolean()).isTrue();
        assertThat(cajaActual(admin).get("resumen").get("saldoEsperado").decimalValue()).isEqualByComparingTo("0");
    }
}
