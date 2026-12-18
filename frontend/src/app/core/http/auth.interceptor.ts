import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { API } from '../api/api.config';
import { AuthService } from '../auth/auth.service';
import { SIN_AUTENTICACION } from './http-context';

/**
 * Agrega el token y el parqueadero seleccionado a las peticiones de la API.
 * Ante un 401 renueva el token una vez y reintenta; si no puede, cierra la sesión.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(API) || req.context.get(SIN_AUTENTICACION)) {
    return next(req);
  }
  const auth = inject(AuthService);

  const preparar = (r: HttpRequest<unknown>) => {
    const headers: Record<string, string> = {};
    const token = auth.accessToken;
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }
    const parqueadero = auth.parqueaderoId();
    if (parqueadero != null && !r.headers.has('X-Parqueadero-Id')) {
      headers['X-Parqueadero-Id'] = String(parqueadero);
    }
    return r.clone({ setHeaders: headers });
  };

  return next(preparar(req)).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401 || !auth.tieneRefreshToken()) {
        if (error instanceof HttpErrorResponse && error.status === 401) {
          auth.finalizarSesion(true);
        }
        return throwError(() => error);
      }
      return auth.refrescarToken().pipe(
        catchError(() => {
          auth.finalizarSesion(true);
          return throwError(() => error);
        }),
        switchMap(() => next(preparar(req))),
      );
    }),
  );
};
