import { DestroyRef, inject, Injectable, signal } from '@angular/core';

/** Hora actual compartida que se actualiza cada segundo (tiempos de permanencia en vivo). */
@Injectable({ providedIn: 'root' })
export class RelojService {
  private readonly _ahora = signal(Date.now());
  readonly ahora = this._ahora.asReadonly();

  constructor() {
    const id = setInterval(() => this._ahora.set(Date.now()), 1000);
    inject(DestroyRef).onDestroy(() => clearInterval(id));
  }
}

/** Minutos completos entre una fecha ISO y un instante en milisegundos. */
export function minutosDesde(iso: string, ahora: number): number {
  return Math.max(0, Math.floor((ahora - new Date(iso).getTime()) / 60000));
}

/** 135 -> "2 h 15 min"; 1500 -> "1 d 1 h 0 min". */
export function formatoPermanencia(minutos: number): string {
  const d = Math.floor(minutos / 1440);
  const h = Math.floor((minutos % 1440) / 60);
  const m = minutos % 60;
  if (d > 0) {
    return `${d} d ${h} h ${m} min`;
  }
  return h > 0 ? `${h} h ${String(m).padStart(2, '0')} min` : `${m} min`;
}

/** Tono del indicador visual de permanencia. */
export function tonoPermanencia(minutos: number): 'exito' | 'info' | 'alerta' | 'peligro' {
  if (minutos < 60) {
    return 'exito';
  }
  if (minutos < 180) {
    return 'info';
  }
  return minutos < 720 ? 'alerta' : 'peligro';
}
