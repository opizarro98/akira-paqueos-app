package com.akira.parqueos.tarifa.calculo;

import static org.assertj.core.api.Assertions.assertThat;

import com.akira.parqueos.tarifa.calculo.ReglasTarifa.Regla;
import com.akira.parqueos.tarifa.domain.Redondeo;
import com.akira.parqueos.tarifa.domain.TipoRegla;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class CalculadoraTarifaTest {

    private static final ZoneId ZONA = ZoneId.of("America/Guayaquil");

    private static Regla tramo(int desde, Integer hasta, int unidad, String valor, Redondeo r) {
        return new Regla(TipoRegla.TRAMO, desde, desde, hasta, unidad, new BigDecimal(valor), r, null, null, null, null);
    }

    private static Regla franja(TipoRegla tipo, String ini, String fin, int unidad, String valor, String dias) {
        return new Regla(tipo, 50, 0, null, unidad, new BigDecimal(valor), Redondeo.ARRIBA,
                LocalTime.parse(ini), LocalTime.parse(fin), dias, null);
    }

    private static ReglasTarifa reglas(int tolerancia, String minimo, String tope, Regla... r) {
        return new ReglasTarifa(tolerancia, new BigDecimal(minimo), tope == null ? null : new BigDecimal(tope), List.of(r));
    }

    /** 18/12/2026 es viernes. */
    private static Instant hora(String fechaHora) {
        return LocalDateTime.parse(fechaHora).atZone(ZONA).toInstant();
    }

    private static BigDecimal total(ReglasTarifa r, String desde, String hasta) {
        return CalculadoraTarifa.calcular(r, hora(desde), hora(hasta), ZONA).subtotal();
    }

    @Test
    void ejemploDeLaEspecificacion_horaOFraccion() {
        ReglasTarifa r = reglas(0, "0", null, tramo(0, null, 60, "1.00", Redondeo.ARRIBA));
        Liquidacion l = CalculadoraTarifa.calcular(r, hora("2026-12-18T10:00"), hora("2026-12-18T12:30"), ZONA);
        assertThat(l.minutos()).isEqualTo(150);
        assertThat(l.subtotal()).isEqualByComparingTo("3.00");
    }

    @Test
    void toleranciaNoCobraYAlSuperarlaSeCobraDesdeElInicio() {
        ReglasTarifa r = reglas(10, "0", null, tramo(0, null, 60, "1.00", Redondeo.ARRIBA));
        Liquidacion dentro = CalculadoraTarifa.calcular(r, hora("2026-12-18T10:00"), hora("2026-12-18T10:10"), ZONA);
        assertThat(dentro.enTolerancia()).isTrue();
        assertThat(dentro.subtotal()).isEqualByComparingTo("0");
        assertThat(total(r, "2026-12-18T10:00", "2026-12-18T10:11")).isEqualByComparingTo("1.00");
    }

    @Test
    void tramosConsecutivos_primeraHoraYFracciones() {
        ReglasTarifa r = reglas(0, "0", null,
                tramo(0, 60, 60, "1.00", Redondeo.ARRIBA),
                tramo(60, null, 15, "0.25", Redondeo.ARRIBA));
        assertThat(total(r, "2026-12-18T10:00", "2026-12-18T10:20")).isEqualByComparingTo("1.00");
        // 60 min + 16 min => 1.00 + 2 fracciones
        assertThat(total(r, "2026-12-18T10:00", "2026-12-18T11:16")).isEqualByComparingTo("1.50");
    }

    @Test
    void elUltimoTramoCerradoSeExtiende() {
        ReglasTarifa r = reglas(0, "0", null, tramo(0, 60, 30, "0.50", Redondeo.ARRIBA));
        assertThat(total(r, "2026-12-18T10:00", "2026-12-18T11:31")).isEqualByComparingTo("2.00");
    }

    @Test
    void redondeoAbajoYProporcional() {
        ReglasTarifa abajo = reglas(0, "0", null, tramo(0, null, 60, "1.00", Redondeo.ABAJO));
        assertThat(total(abajo, "2026-12-18T10:00", "2026-12-18T12:59")).isEqualByComparingTo("2.00");
        ReglasTarifa prop = reglas(0, "0", null, tramo(0, null, 60, "1.00", Redondeo.PROPORCIONAL));
        assertThat(total(prop, "2026-12-18T10:00", "2026-12-18T11:30")).isEqualByComparingTo("1.50");
    }

    @Test
    void tarifaMinimaYTopePorCada24Horas() {
        ReglasTarifa r = reglas(0, "1.50", "10.00", tramo(0, null, 60, "1.00", Redondeo.ARRIBA));
        assertThat(total(r, "2026-12-18T10:00", "2026-12-18T10:30")).isEqualByComparingTo("1.50");
        // 20 h => 20.00, tope 10
        assertThat(total(r, "2026-12-18T08:00", "2026-12-19T04:00")).isEqualByComparingTo("10.00");
        // 26 h => dos bloques de 24 h iniciados => tope 20
        assertThat(total(r, "2026-12-18T08:00", "2026-12-19T10:00")).isEqualByComparingTo("20.00");
    }

    @Test
    void tarifaDiariaConRestoPorTramosLimitadoAlValorDelDia() {
        Regla dia = new Regla(TipoRegla.DIARIA, 9, 0, null, 1440, new BigDecimal("8.00"), Redondeo.ARRIBA,
                null, null, null, null);
        ReglasTarifa r = reglas(0, "0", null, tramo(0, null, 60, "1.00", Redondeo.ARRIBA), dia);
        // 1 día + 3 h => 8 + 3
        assertThat(total(r, "2026-12-18T10:00", "2026-12-19T13:00")).isEqualByComparingTo("11.00");
        // 1 día + 12 h => 8 + min(12, 8)
        assertThat(total(r, "2026-12-18T10:00", "2026-12-19T22:00")).isEqualByComparingTo("16.00");
    }

    @Test
    void tarifaNocturnaCobraLosMinutosDentroDeLaFranja() {
        // Nocturna 22:00-06:00 tarifa plana de 3.00 por la noche (unidad = 8 h)
        ReglasTarifa r = reglas(0, "0", null,
                tramo(0, null, 60, "1.00", Redondeo.ARRIBA),
                franja(TipoRegla.NOCTURNA, "22:00", "06:00", 480, "3.00", null));
        // 20:00-08:00: 2 h base antes + 2 h después = 4 h => 4.00; 8 h nocturnas => 3.00
        Liquidacion l = CalculadoraTarifa.calcular(r, hora("2026-12-18T20:00"), hora("2026-12-19T08:00"), ZONA);
        assertThat(l.subtotal()).isEqualByComparingTo("7.00");
        assertThat(l.lineas()).hasSize(2);
    }

    @Test
    void tarifaEspecialPorDiaDeSemanaTienePrioridad() {
        // Sábado (6) de 08:00 a 20:00 a 0.50 la hora
        ReglasTarifa r = reglas(0, "0", null,
                tramo(0, null, 60, "1.00", Redondeo.ARRIBA),
                franja(TipoRegla.ESPECIAL, "08:00", "20:00", 60, "0.50", "6"));
        assertThat(total(r, "2026-12-19T10:00", "2026-12-19T12:00")).isEqualByComparingTo("1.00");
        // Viernes: no aplica
        assertThat(total(r, "2026-12-18T10:00", "2026-12-18T12:00")).isEqualByComparingTo("2.00");
    }

    @Test
    void franjaQueCruzaMedianocheUsaElDiaEnQueEmpezo() {
        Regla viernesNoche = franja(TipoRegla.ESPECIAL, "22:00", "06:00", 60, "0.10", "5");
        assertThat(CalculadoraTarifa.aplica(viernesNoche, LocalDateTime.parse("2026-12-19T02:00"))).isTrue();
        assertThat(CalculadoraTarifa.aplica(viernesNoche, LocalDateTime.parse("2026-12-20T02:00"))).isFalse();
    }

    @Test
    void permanenciaDeCeroMinutosSinToleranciaCobraLaPrimeraFraccion() {
        ReglasTarifa r = reglas(0, "0", null, tramo(0, null, 60, "1.00", Redondeo.ARRIBA));
        assertThat(total(r, "2026-12-18T10:00", "2026-12-18T10:00")).isEqualByComparingTo("1.00");
    }
}
