import { inject, Injectable } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { catchError, EMPTY, Observable, switchMap, throwError } from 'rxjs';
import { Autorizacion } from '../api/cajas.api';
import { mensajeDeError, problemaDe } from '../http/problema';
import { AutorizacionDialogo, DatosAutorizacion } from '../../shared/autorizacion-dialogo';
import { NotificacionService } from './notificacion.service';

const CODIGOS = new Set(['AUTORIZACION_REQUERIDA', 'AUTORIZACION_INVALIDA']);

/**
 * Ejecuta una operación que el backend puede rechazar por falta de autorización.
 * Si responde AUTORIZACION_REQUERIDA o AUTORIZACION_INVALIDA, pide las credenciales de un
 * supervisor y la reintenta. Si el usuario cancela, el observable termina sin emitir.
 * Los demás errores se notifican y se propagan (la operación debe usar el contexto silencioso).
 */
@Injectable({ providedIn: 'root' })
export class AutorizacionFlujo {
  private readonly dialog = inject(MatDialog);
  private readonly notificacion = inject(NotificacionService);

  ejecutar<T>(operacion: (autorizacion: Autorizacion | null) => Observable<T>, titulo: string,
              opciones: { notificarErrores?: boolean } = {}): Observable<T> {
    const intentar = (autorizacion: Autorizacion | null): Observable<T> => operacion(autorizacion).pipe(
      catchError((error: unknown) => {
        const problema = problemaDe(error);
        if (problema?.codigo && CODIGOS.has(problema.codigo)) {
          const datos: DatosAutorizacion = {
            titulo,
            mensaje: problema.detail,
            error: problema.codigo === 'AUTORIZACION_INVALIDA',
          };
          return this.dialog.open(AutorizacionDialogo, { width: '420px', data: datos }).afterClosed().pipe(
            switchMap((credenciales?: Autorizacion) => (credenciales ? intentar(credenciales) : EMPTY)),
          );
        }
        if (opciones.notificarErrores !== false) {
          this.notificacion.error(mensajeDeError(error));
        }
        return throwError(() => error);
      }),
    );
    return intentar(null);
  }
}
