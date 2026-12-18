import { Injectable } from '@angular/core';

const ACCESS = 'akira.accessToken';
const REFRESH = 'akira.refreshToken';
const PARQUEADERO = 'akira.parqueaderoId';

/** Persistencia de tokens y del parqueadero seleccionado en localStorage. */
@Injectable({ providedIn: 'root' })
export class TokenStorage {
  get accessToken(): string | null {
    return localStorage.getItem(ACCESS);
  }

  get refreshToken(): string | null {
    return localStorage.getItem(REFRESH);
  }

  guardarTokens(access: string, refresh: string): void {
    localStorage.setItem(ACCESS, access);
    localStorage.setItem(REFRESH, refresh);
  }

  get parqueaderoId(): number | null {
    const v = localStorage.getItem(PARQUEADERO);
    return v ? Number(v) : null;
  }

  set parqueaderoId(id: number | null) {
    if (id == null) {
      localStorage.removeItem(PARQUEADERO);
    } else {
      localStorage.setItem(PARQUEADERO, String(id));
    }
  }

  limpiar(): void {
    localStorage.removeItem(ACCESS);
    localStorage.removeItem(REFRESH);
  }
}
