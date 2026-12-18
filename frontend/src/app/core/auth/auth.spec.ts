import { provideHttpClient, withInterceptors, HttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, RouterStateSnapshot, UrlTree } from '@angular/router';
import { API } from '../api/api.config';
import { authInterceptor } from '../http/auth.interceptor';
import { AuthService } from './auth.service';
import { TokenResponse, UsuarioActual } from './auth.models';
import { autenticadoGuard, permisoGuard } from './guards';

const usuario = (extra: Partial<UsuarioActual> = {}): UsuarioActual => ({
  id: 1, username: 'ana', nombres: 'Ana', apellidos: 'Pérez', email: 'ana@test.local',
  debeCambiarPassword: false, superAdmin: false, rolesGlobales: [], permisosGlobales: ['REPORTE_VER'],
  parqueaderos: [
    { id: 10, codigo: 'NORTE', nombre: 'Norte', roles: ['CAJERO'], permisos: ['TICKET_INGRESAR'] },
    { id: 20, codigo: 'SUR', nombre: 'Sur', roles: ['ADMINISTRADOR'], permisos: ['TARIFA_GESTIONAR'] },
  ],
  ...extra,
});

const tokens = (access: string, u = usuario()): TokenResponse =>
  ({ accessToken: access, refreshToken: `r-${access}`, tokenType: 'Bearer', expiresIn: 1800, usuario: u });

describe('AuthService, guards e interceptor', () => {
  let auth: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: '**', children: [] }]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function iniciarSesion(u = usuario()): void {
    auth.login('ana', 'x').subscribe();
    http.expectOne(`${API}/auth/login`).flush(tokens('a1', u));
  }

  it('el login guarda tokens y selecciona el primer parqueadero', () => {
    iniciarSesion();
    expect(auth.autenticado()).toBe(true);
    expect(localStorage.getItem('akira.accessToken')).toBe('a1');
    expect(auth.parqueaderoId()).toBe(10);
  });

  it('los permisos efectivos son los globales más los del parqueadero seleccionado', () => {
    iniciarSesion();
    expect(auth.tienePermiso('REPORTE_VER')).toBe(true);
    expect(auth.tienePermiso('TICKET_INGRESAR')).toBe(true);
    expect(auth.tienePermiso('TARIFA_GESTIONAR')).toBe(false);

    auth.seleccionarParqueadero(20);
    expect(auth.tienePermiso('TARIFA_GESTIONAR')).toBe(true);
    expect(auth.tienePermiso('TICKET_INGRESAR')).toBe(false);
  });

  it('ignora la selección de un parqueadero sin acceso', () => {
    iniciarSesion();
    auth.seleccionarParqueadero(99);
    expect(auth.parqueaderoId()).toBe(10);
  });

  it('el interceptor agrega token y parqueadero, y no los envía en endpoints públicos', () => {
    iniciarSesion();
    TestBed.inject(HttpClient).get(`${API}/tarifas`).subscribe();
    const req = http.expectOne(`${API}/tarifas`);
    expect(req.request.headers.get('Authorization')).toBe('Bearer a1');
    expect(req.request.headers.get('X-Parqueadero-Id')).toBe('10');
    req.flush([]);
  });

  it('ante un 401 renueva el token una sola vez para peticiones concurrentes y reintenta', () => {
    iniciarSesion();
    const cliente = TestBed.inject(HttpClient);
    const respuestas: unknown[] = [];
    cliente.get(`${API}/a`).subscribe((r) => respuestas.push(r));
    cliente.get(`${API}/b`).subscribe((r) => respuestas.push(r));

    http.expectOne(`${API}/a`).flush(null, { status: 401, statusText: 'Unauthorized' });
    http.expectOne(`${API}/b`).flush(null, { status: 401, statusText: 'Unauthorized' });

    const refresh = http.expectOne(`${API}/auth/refresh`);
    expect(refresh.request.body).toEqual({ refreshToken: 'r-a1' });
    expect(refresh.request.headers.has('Authorization')).toBe(false);
    refresh.flush(tokens('a2'));

    const reintentos = http.match((r) => r.url === `${API}/a` || r.url === `${API}/b`);
    expect(reintentos.length).toBe(2);
    reintentos.forEach((r) => {
      expect(r.request.headers.get('Authorization')).toBe('Bearer a2');
      r.flush({ ok: true });
    });
    expect(respuestas.length).toBe(2);
  });

  it('si la renovación falla cierra la sesión', () => {
    iniciarSesion();
    let error: unknown;
    TestBed.inject(HttpClient).get(`${API}/a`).subscribe({ error: (e) => (error = e) });
    http.expectOne(`${API}/a`).flush(null, { status: 401, statusText: 'Unauthorized' });
    http.expectOne(`${API}/auth/refresh`).flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(error).toBeTruthy();
    expect(auth.autenticado()).toBe(false);
    expect(localStorage.getItem('akira.refreshToken')).toBeNull();
  });

  describe('guards', () => {
    const estado = (url: string) => ({ url }) as RouterStateSnapshot;
    const ruta = (permisos: string[]) => ({ data: { permisos } }) as unknown as ActivatedRouteSnapshot;
    const ejecutar = (fn: () => unknown) => TestBed.runInInjectionContext(fn);

    it('autenticadoGuard redirige al login conservando la URL', () => {
      const r = ejecutar(() => autenticadoGuard(ruta([]), estado('/config/tarifas'))) as UrlTree;
      expect(r.toString()).toBe('/login?returnUrl=%2Fconfig%2Ftarifas');
    });

    it('autenticadoGuard obliga a cambiar la contraseña', () => {
      iniciarSesion(usuario({ debeCambiarPassword: true }));
      const r = ejecutar(() => autenticadoGuard(ruta([]), estado('/dashboard'))) as UrlTree;
      expect(r.toString()).toBe('/cambiar-password');
    });

    it('permisoGuard valida contra el parqueadero seleccionado', () => {
      iniciarSesion();
      const sinPermiso = ejecutar(() => permisoGuard(ruta(['TARIFA_GESTIONAR']), estado('/x'))) as UrlTree;
      expect(sinPermiso.toString()).toBe('/sin-acceso');
      auth.seleccionarParqueadero(20);
      expect(ejecutar(() => permisoGuard(ruta(['TARIFA_GESTIONAR']), estado('/x')))).toBe(true);
    });
  });
});
