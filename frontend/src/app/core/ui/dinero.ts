/** Redondeo a centavos evitando errores de coma flotante (0.1 + 0.2). */
export function centavos(valor: number): number {
  return Math.round((valor + Number.EPSILON) * 100) / 100;
}

/**
 * Montos sugeridos para un pago en efectivo: el valor exacto y los billetes o
 * múltiplos más cercanos por encima (p. ej. 3.25 -> 3.25, 4, 5, 10, 20).
 */
export function sugerenciasEfectivo(total: number, maximo = 5): number[] {
  const exacto = centavos(total);
  if (exacto <= 0) {
    return [];
  }
  const valores = new Set<number>([exacto]);
  for (const base of [1, 5, 10, 20, 50, 100]) {
    const v = Math.ceil(exacto / base) * base;
    if (v > exacto) {
      valores.add(v);
    }
  }
  return [...valores].sort((a, b) => a - b).slice(0, maximo);
}

/** Denominaciones de dólar para el arqueo de caja (billetes y monedas). */
export const DENOMINACIONES_USD = [100, 50, 20, 10, 5, 1, 0.5, 0.25, 0.1, 0.05, 0.01];

/** Total contado a partir de cantidades por denominación. */
export function totalArqueo(conteo: Record<string, number | null | undefined>): number {
  return centavos(Object.entries(conteo).reduce((s, [d, n]) => s + Number(d) * (n ?? 0), 0));
}
