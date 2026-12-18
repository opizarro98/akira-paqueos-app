package com.akira.parqueos.tarifa.calculo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado del cálculo: minutos de permanencia, desglose por regla y subtotal (antes de descuentos).
 */
public record Liquidacion(long minutos, boolean enTolerancia, List<Linea> lineas, BigDecimal subtotal) {

    /** Una línea del desglose: concepto, minutos cubiertos, unidades cobradas y valor. */
    public record Linea(String concepto, long minutos, BigDecimal unidades, BigDecimal valorUnidad, BigDecimal valor) {
    }
}
