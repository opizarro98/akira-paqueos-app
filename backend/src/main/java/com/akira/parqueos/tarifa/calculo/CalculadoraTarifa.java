package com.akira.parqueos.tarifa.calculo;

import com.akira.parqueos.tarifa.calculo.ReglasTarifa.Regla;
import com.akira.parqueos.tarifa.domain.Redondeo;
import com.akira.parqueos.tarifa.domain.TipoRegla;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Motor de cálculo de tarifas. No contiene valores fijos: todo sale de las reglas configuradas.
 *
 * <ol>
 *   <li>Permanencia en minutos completos. Si no supera la tolerancia (mayor que 0), no se cobra.</li>
 *   <li>Cada minuto se asigna a una franja: ESPECIAL (con días y horario) tiene prioridad sobre
 *       NOCTURNA; los demás minutos son la permanencia base.</li>
 *   <li>Las franjas se cobran por unidades: minutos / unidad, redondeado según la regla.</li>
 *   <li>La base se cobra con los TRAMOS consecutivos (el último tramo se extiende si está cerrado).
 *       Si hay regla DIARIA, cada bloque completo cuesta su valor y el resto se cobra por tramos
 *       sin superar el valor del día.</li>
 *   <li>Se aplica la tarifa mínima y luego el tope por cada bloque de 24 h iniciado.</li>
 * </ol>
 */
public final class CalculadoraTarifa {

    static final int MINUTOS_DIA = 1440;

    private CalculadoraTarifa() {
    }

    public static Liquidacion calcular(ReglasTarifa reglas, Instant ingreso, Instant salida, ZoneId zona) {
        long minutos = Math.max(0, Duration.between(ingreso, salida).toSeconds() / 60);
        if (reglas.toleranciaMinutos() > 0 && minutos <= reglas.toleranciaMinutos()) {
            return new Liquidacion(minutos, true,
                    List.of(new Liquidacion.Linea("Dentro de la tolerancia de " + reglas.toleranciaMinutos() + " min",
                            minutos, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)),
                    BigDecimal.ZERO.setScale(2));
        }
        // Una permanencia de 0 minutos fuera de tolerancia cuenta como la primera fracción
        long efectivos = Math.max(1, minutos);
        List<Liquidacion.Linea> lineas = new ArrayList<>();

        // 1. Minutos por franja horaria
        List<Regla> franjas = new ArrayList<>(reglas.deTipo(TipoRegla.ESPECIAL));
        franjas.addAll(reglas.deTipo(TipoRegla.NOCTURNA));
        Map<Regla, Long> porFranja = new LinkedHashMap<>();
        long base = efectivos;
        if (!franjas.isEmpty()) {
            LocalDateTime inicio = LocalDateTime.ofInstant(ingreso, zona);
            for (long m = 0; m < efectivos; m++) {
                LocalDateTime t = inicio.plusMinutes(m);
                for (Regla f : franjas) {
                    if (aplica(f, t)) {
                        porFranja.merge(f, 1L, Long::sum);
                        base--;
                        break;
                    }
                }
            }
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Regla, Long> e : porFranja.entrySet()) {
            Regla f = e.getKey();
            BigDecimal unidades = unidades(e.getValue(), f.unidadMinutos(), f.redondeo());
            BigDecimal valor = monto(unidades, f.valorUnidad());
            lineas.add(new Liquidacion.Linea(concepto(f), e.getValue(), unidades, f.valorUnidad(), valor));
            total = total.add(valor);
        }

        // 2. Permanencia base: días completos + tramos
        if (base > 0) {
            List<Regla> diarias = reglas.deTipo(TipoRegla.DIARIA);
            List<Regla> tramos = reglas.deTipo(TipoRegla.TRAMO).stream()
                    .sorted(Comparator.comparingInt(Regla::minutosDesde)).toList();
            if (!diarias.isEmpty()) {
                Regla dia = diarias.getFirst();
                long bloques = base / dia.unidadMinutos();
                long resto = base % dia.unidadMinutos();
                if (bloques > 0) {
                    BigDecimal valor = monto(BigDecimal.valueOf(bloques), dia.valorUnidad());
                    lineas.add(new Liquidacion.Linea(concepto(dia), bloques * dia.unidadMinutos(),
                            BigDecimal.valueOf(bloques), dia.valorUnidad(), valor));
                    total = total.add(valor);
                }
                if (resto > 0) {
                    if (tramos.isEmpty()) {
                        BigDecimal unidades = unidades(resto, dia.unidadMinutos(), dia.redondeo());
                        BigDecimal valor = monto(unidades, dia.valorUnidad());
                        lineas.add(new Liquidacion.Linea(concepto(dia) + " (fracción)", resto, unidades,
                                dia.valorUnidad(), valor));
                        total = total.add(valor);
                    } else {
                        List<Liquidacion.Linea> parciales = tramos(tramos, resto);
                        BigDecimal suma = parciales.stream().map(Liquidacion.Linea::valor)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                        lineas.addAll(parciales);
                        total = total.add(suma);
                        if (suma.compareTo(dia.valorUnidad()) > 0) {
                            BigDecimal ajuste = dia.valorUnidad().subtract(suma);
                            lineas.add(ajuste("Máximo de un día por la fracción", resto, ajuste));
                            total = total.add(ajuste);
                        }
                    }
                }
            } else {
                List<Liquidacion.Linea> parciales = tramos(tramos, base);
                lineas.addAll(parciales);
                total = total.add(parciales.stream().map(Liquidacion.Linea::valor)
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
            }
        }

        // 3. Mínimo y tope
        if (total.compareTo(reglas.valorMinimo()) < 0) {
            lineas.add(ajuste("Ajuste a tarifa mínima", 0, reglas.valorMinimo().subtract(total)));
            total = reglas.valorMinimo();
        }
        if (reglas.topeDiario() != null) {
            long bloques = Math.max(1, (efectivos + MINUTOS_DIA - 1) / MINUTOS_DIA);
            BigDecimal tope = reglas.topeDiario().multiply(BigDecimal.valueOf(bloques));
            if (total.compareTo(tope) > 0) {
                lineas.add(ajuste("Tope de " + reglas.topeDiario() + " por cada 24 h", 0, tope.subtract(total)));
                total = tope;
            }
        }
        return new Liquidacion(minutos, false, List.copyOf(lineas), total.setScale(2, RoundingMode.HALF_UP));
    }

    /** Tramos consecutivos desde el minuto 0; los minutos que excedan el último tramo usan su misma regla. */
    private static List<Liquidacion.Linea> tramos(List<Regla> tramos, long minutos) {
        List<Liquidacion.Linea> lineas = new ArrayList<>();
        for (int i = 0; i < tramos.size(); i++) {
            Regla t = tramos.get(i);
            boolean ultimo = i == tramos.size() - 1;
            long fin = ultimo || t.minutosHasta() == null ? Long.MAX_VALUE : t.minutosHasta();
            long dentro = Math.min(minutos, fin) - t.minutosDesde();
            if (dentro <= 0) {
                continue;
            }
            BigDecimal unidades = unidades(dentro, t.unidadMinutos(), t.redondeo());
            BigDecimal valor = monto(unidades, t.valorUnidad());
            lineas.add(new Liquidacion.Linea(concepto(t), dentro, unidades, t.valorUnidad(), valor));
        }
        return lineas;
    }

    /** Indica si el minuto local cae en la franja de la regla (los horarios pueden cruzar la medianoche). */
    static boolean aplica(Regla r, LocalDateTime t) {
        LocalTime hora = t.toLocalTime();
        LocalTime ini = r.horaInicio();
        LocalTime fin = r.horaFin();
        boolean enHorario;
        LocalDateTime referencia = t;
        if (ini == null || fin == null || ini.equals(fin)) {
            enHorario = true;
        } else if (ini.isBefore(fin)) {
            enHorario = !hora.isBefore(ini) && hora.isBefore(fin);
        } else {
            enHorario = !hora.isBefore(ini) || hora.isBefore(fin);
            // Tras la medianoche la franja pertenece al día en que empezó (ej. viernes 22:00 a sábado 06:00)
            if (hora.isBefore(fin)) {
                referencia = t.minusDays(1);
            }
        }
        if (!enHorario) {
            return false;
        }
        if (r.diasSemana() == null || r.diasSemana().isBlank()) {
            return true;
        }
        int dia = referencia.getDayOfWeek().getValue();
        return Arrays.stream(r.diasSemana().split(",")).map(String::trim).anyMatch(d -> d.equals(String.valueOf(dia)));
    }

    static BigDecimal unidades(long minutos, int unidadMinutos, Redondeo redondeo) {
        BigDecimal exacto = BigDecimal.valueOf(minutos).divide(BigDecimal.valueOf(unidadMinutos), 4, RoundingMode.HALF_UP);
        return switch (redondeo) {
            case ARRIBA -> BigDecimal.valueOf((minutos + unidadMinutos - 1) / unidadMinutos);
            case ABAJO -> BigDecimal.valueOf(minutos / unidadMinutos);
            case PROPORCIONAL -> exacto;
        };
    }

    private static BigDecimal monto(BigDecimal unidades, BigDecimal valorUnidad) {
        return unidades.multiply(valorUnidad).setScale(2, RoundingMode.HALF_UP);
    }

    private static Liquidacion.Linea ajuste(String concepto, long minutos, BigDecimal valor) {
        return new Liquidacion.Linea(concepto, minutos, BigDecimal.ONE, valor, valor.setScale(2, RoundingMode.HALF_UP));
    }

    private static String concepto(Regla r) {
        if (r.descripcion() != null && !r.descripcion().isBlank()) {
            return r.descripcion();
        }
        String cada = describirMinutos(r.unidadMinutos());
        return switch (r.tipoRegla()) {
            case TRAMO -> r.minutosHasta() == null
                    ? "Desde el minuto " + r.minutosDesde() + ", cada " + cada
                    : "Minutos " + r.minutosDesde() + "-" + r.minutosHasta() + ", cada " + cada;
            case DIARIA -> "Tarifa por " + cada;
            case NOCTURNA -> "Tarifa nocturna " + r.horaInicio() + "-" + r.horaFin() + ", cada " + cada;
            case ESPECIAL -> "Tarifa especial" + (r.horaInicio() != null ? " " + r.horaInicio() + "-" + r.horaFin() : "")
                    + ", cada " + cada;
        };
    }

    public static String describirMinutos(int minutos) {
        if (minutos % MINUTOS_DIA == 0) {
            int d = minutos / MINUTOS_DIA;
            return d == 1 ? "día" : d + " días";
        }
        if (minutos % 60 == 0) {
            int h = minutos / 60;
            return h == 1 ? "hora" : h + " horas";
        }
        return minutos + " min";
    }
}
