package com.akira.parqueos.tarifa.calculo;

import com.akira.parqueos.tarifa.domain.Redondeo;
import com.akira.parqueos.tarifa.domain.Tarifa;
import com.akira.parqueos.tarifa.domain.TarifaDetalle;
import com.akira.parqueos.tarifa.domain.TipoRegla;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

/**
 * Reglas de cobro independientes de la base de datos. Es lo que se guarda como copia
 * (snapshot) en cada ticket, de modo que los cambios posteriores de la tarifa no lo afecten.
 */
public record ReglasTarifa(int toleranciaMinutos, BigDecimal valorMinimo, BigDecimal topeDiario, List<Regla> reglas) {

    public ReglasTarifa {
        valorMinimo = valorMinimo == null ? BigDecimal.ZERO : valorMinimo;
        reglas = reglas == null ? List.of()
                : reglas.stream().sorted(Comparator.comparingInt(Regla::orden)).toList();
    }

    public record Regla(TipoRegla tipoRegla, int orden, int minutosDesde, Integer minutosHasta, int unidadMinutos,
                        BigDecimal valorUnidad, Redondeo redondeo, LocalTime horaInicio, LocalTime horaFin,
                        String diasSemana, String descripcion) {

        public Regla {
            redondeo = redondeo == null ? Redondeo.ARRIBA : redondeo;
        }

        public static Regla de(TarifaDetalle d) {
            return new Regla(d.getTipoRegla(), d.getOrden(), d.getMinutosDesde(), d.getMinutosHasta(),
                    d.getUnidadMinutos(), d.getValorUnidad(), d.getRedondeo(), d.getHoraInicio(), d.getHoraFin(),
                    d.getDiasSemana(), d.getDescripcion());
        }
    }

    public static ReglasTarifa de(Tarifa t) {
        return new ReglasTarifa(t.getToleranciaMinutos(), t.getValorMinimo(), t.getTopeDiario(),
                t.getDetalles().stream().map(Regla::de).toList());
    }

    public List<Regla> deTipo(TipoRegla tipo) {
        return reglas.stream().filter(r -> r.tipoRegla() == tipo).toList();
    }
}
