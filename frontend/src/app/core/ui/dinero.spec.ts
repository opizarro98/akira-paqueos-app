import { describe, expect, it } from 'vitest';
import { centavos, sugerenciasEfectivo, totalArqueo } from './dinero';

describe('dinero', () => {
  it('redondea a centavos sin errores de coma flotante', () => {
    expect(centavos(0.1 + 0.2)).toBe(0.3);
    expect(centavos(1.005)).toBe(1.01);
  });

  it('sugiere el valor exacto y los billetes superiores', () => {
    expect(sugerenciasEfectivo(3.25)).toEqual([3.25, 4, 5, 10, 20]);
    expect(sugerenciasEfectivo(5)).toEqual([5, 10, 20, 50, 100]);
    expect(sugerenciasEfectivo(0)).toEqual([]);
  });

  it('suma el arqueo por denominación', () => {
    expect(totalArqueo({ '20': 2, '1': 3, '0.25': 3, '0.1': null })).toBe(43.75);
  });
});
