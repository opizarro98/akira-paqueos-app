import { formatoPermanencia, minutosDesde, tonoPermanencia } from './reloj.service';

describe('Permanencia', () => {
  it('formatea minutos, horas y días', () => {
    expect(formatoPermanencia(7)).toBe('7 min');
    expect(formatoPermanencia(135)).toBe('2 h 15 min');
    expect(formatoPermanencia(1500)).toBe('1 d 1 h 0 min');
  });

  it('calcula minutos completos desde el ingreso', () => {
    const ingreso = new Date('2026-12-18T10:00:00Z');
    expect(minutosDesde(ingreso.toISOString(), ingreso.getTime() + 150 * 60000 + 59000)).toBe(150);
    expect(minutosDesde(ingreso.toISOString(), ingreso.getTime() - 5000)).toBe(0);
  });

  it('asigna el tono del indicador visual', () => {
    expect(tonoPermanencia(30)).toBe('exito');
    expect(tonoPermanencia(120)).toBe('info');
    expect(tonoPermanencia(300)).toBe('alerta');
    expect(tonoPermanencia(800)).toBe('peligro');
  });
});
