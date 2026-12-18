import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { NotificacionService } from '../ui/notificacion.service';
import { SIN_NOTIFICAR_ERROR } from './http-context';
import { mensajeDeError } from './problema';

/** Muestra una notificación para los errores HTTP (excepto 401, que gestiona authInterceptor). */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const notificacion = inject(NotificacionService);
  return next(req).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status !== 401 && !req.context.get(SIN_NOTIFICAR_ERROR)) {
        notificacion.error(mensajeDeError(error));
      }
      return throwError(() => error);
    }),
  );
};
