import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, finalize, map, Observable, of, shareReplay, tap, throwError } from 'rxjs';
import { API } from '../api/api.config';
import { contextoPublico, contextoSilencioso } from '../http/http-context';
import { ParqueaderoAcceso, SesionActiva, TokenResponse, UsuarioActual } from './auth.models';
import { TokenStorage } from './token-storage';

/**
 * Estado de la sesión: usuario actual, parqueadero seleccionado y permisos efectivos.
 * Los permisos efectivos son los globales más los del parqueadero seleccionado.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly storage = inject(TokenStorage);

  private readonly _usuario = signal<UsuarioActual | null>(null);
  private readonly _parqueaderoId = signal<number | null>(null);
  private refresco$: Observable<string> | null = null;

  readonly usuario = this._usuario.asReadonly();
  readonly autenticado = computed(() => this._usuario() !== null);
  readonly parqueaderos = computed(() => this._usuario()?.parqueaderos ?? []);
  readonly parqueaderoActual = computed<ParqueaderoAcceso | null>(
    () => this.parqueaderos().find((p) => p.id === this._parqueaderoId()) ?? null,
  );
  readonly parqueaderoId = computed(() => this.parqueaderoActual()?.id ?? null);

  readonly permisos = computed(() => {
    const u = this._usuario();
    const set = new Set<string>(u?.permisosGlobales ?? []);
    this.parqueaderoActual()?.permisos.forEach((p) => set.add(p));
    return set;
  });

  readonly nombreCompleto = computed(() => {
    const u = this._usuario();
    return u ? `${u.nombres} ${u.apellidos}` : '';
  });

  get accessToken(): string | null {
    return this.storage.accessToken;
  }

  tieneRefreshToken(): boolean {
    return !!this.storage.refreshToken;
  }

  tienePermiso(...permisos: string[]): boolean {
    const actuales = this.permisos();
    return permisos.length === 0 || permisos.some((p) => actuales.has(p));
  }

  /** Al iniciar la aplicación: si hay token, carga el usuario (renovando si hace falta). */
  inicializar(): Observable<unknown> {
    if (!this.storage.accessToken && !this.storage.refreshToken) {
      return of(null);
    }
    return this.cargarUsuario().pipe(catchError(() => {
      this.limpiarSesion();
      return of(null);
    }));
  }

  login(login: string, password: string): Observable<UsuarioActual> {
    return this.http
      .post<TokenResponse>(`${API}/auth/login`, { login, password }, { context: contextoPublico() })
      .pipe(map((r) => this.guardarSesion(r)));
  }

  cargarUsuario(): Observable<UsuarioActual> {
    return this.http.get<UsuarioActual>(`${API}/auth/me`).pipe(tap((u) => this.establecerUsuario(u)));
  }

  /** Renueva el token de acceso. Peticiones concurrentes comparten una única renovación. */
  refrescarToken(): Observable<string> {
    const refreshToken = this.storage.refreshToken;
    if (!refreshToken) {
      return throwError(() => new Error('Sin refresh token'));
    }
    if (!this.refresco$) {
      this.refresco$ = this.http
        .post<TokenResponse>(`${API}/auth/refresh`, { refreshToken }, { context: contextoPublico() })
        .pipe(
          map((r) => {
            this.guardarSesion(r);
            return r.accessToken;
          }),
          finalize(() => (this.refresco$ = null)),
          shareReplay(1),
        );
    }
    return this.refresco$;
  }

  logout(): void {
    if (this.storage.accessToken) {
      this.http.post(`${API}/auth/logout`, null).pipe(catchError(() => of(null))).subscribe();
    }
    this.finalizarSesion();
  }

  /** Cierra la sesión local y vuelve al login (p. ej. tras un refresh fallido). */
  finalizarSesion(expirada = false): void {
    this.limpiarSesion();
    this.router.navigate(['/login'], { queryParams: expirada ? { expirada: 1 } : {} });
  }

  seleccionarParqueadero(id: number): void {
    if (this.parqueaderos().some((p) => p.id === id)) {
      this._parqueaderoId.set(id);
      this.storage.parqueaderoId = id;
    }
  }

  marcarPasswordCambiada(): void {
    const u = this._usuario();
    if (u) {
      this._usuario.set({ ...u, debeCambiarPassword: false });
    }
  }

  cambiarPassword(passwordActual: string, nuevaPassword: string): Observable<void> {
    return this.http
      .post<void>(`${API}/auth/password/cambiar`, { passwordActual, nuevaPassword }, { context: contextoSilencioso() })
      .pipe(tap(() => this.marcarPasswordCambiada()));
  }

  solicitarRecuperacion(email: string): Observable<void> {
    return this.http.post<void>(`${API}/auth/password/olvido`, { email }, { context: contextoPublico() });
  }

  restablecerPassword(token: string, nuevaPassword: string): Observable<void> {
    return this.http.post<void>(`${API}/auth/password/restablecer`, { token, nuevaPassword }, { context: contextoPublico() });
  }

  sesiones(): Observable<SesionActiva[]> {
    return this.http.get<SesionActiva[]>(`${API}/auth/sesiones`);
  }

  cerrarSesionRemota(id: number): Observable<void> {
    return this.http.delete<void>(`${API}/auth/sesiones/${id}`);
  }

  private guardarSesion(r: TokenResponse): UsuarioActual {
    this.storage.guardarTokens(r.accessToken, r.refreshToken);
    this.establecerUsuario(r.usuario);
    return r.usuario;
  }

  private establecerUsuario(u: UsuarioActual): void {
    this._usuario.set(u);
    const guardado = this.storage.parqueaderoId;
    const valido = u.parqueaderos.find((p) => p.id === guardado) ?? u.parqueaderos[0] ?? null;
    this._parqueaderoId.set(valido?.id ?? null);
    this.storage.parqueaderoId = valido?.id ?? null;
  }

  private limpiarSesion(): void {
    this.storage.limpiar();
    this._usuario.set(null);
  }
}
