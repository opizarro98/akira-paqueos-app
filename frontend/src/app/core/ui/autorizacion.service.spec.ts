import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { Observable, of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { Autorizacion } from '../api/cajas.api';
import { AutorizacionFlujo } from './autorizacion.service';
import { NotificacionService } from './notificacion.service';

const problema = (codigo: string, detail = 'Requiere supervisor') =>
  new HttpErrorResponse({ status: 422, error: { status: 422, title: 'x', detail, codigo } });

function preparar(respuestasDialogo: (Autorizacion | undefined)[]) {
  const dialog = { open: vi.fn(() => ({ afterClosed: () => of(respuestasDialogo.shift()) })) };
  const notificacion = { error: vi.fn(), exito: vi.fn() };
  TestBed.configureTestingModule({
    providers: [{ provide: MatDialog, useValue: dialog }, { provide: NotificacionService, useValue: notificacion }],
  });
  return { flujo: TestBed.inject(AutorizacionFlujo), dialog, notificacion };
}

describe('AutorizacionFlujo', () => {
  it('pide credenciales y reintenta cuando el servidor exige autorización', () => {
    const { flujo, dialog } = preparar([{ usuario: 'super', password: 'x' }]);
    const recibidas: (Autorizacion | null)[] = [];
    const operacion = (aut: Autorizacion | null): Observable<string> => {
      recibidas.push(aut);
      return aut ? of('ok') : throwError(() => problema('AUTORIZACION_REQUERIDA'));
    };
    let resultado: string | undefined;
    flujo.ejecutar(operacion, 'Autorizar').subscribe((r) => (resultado = r));
    expect(resultado).toBe('ok');
    expect(recibidas).toEqual([null, { usuario: 'super', password: 'x' }]);
    expect(dialog.open).toHaveBeenCalledTimes(1);
  });

  it('vuelve a pedir credenciales si son inválidas y termina sin emitir si se cancela', () => {
    const { flujo, dialog } = preparar([{ usuario: 'super', password: 'mala' }, undefined]);
    const operacion = (aut: Autorizacion | null) =>
      throwError(() => problema(aut ? 'AUTORIZACION_INVALIDA' : 'AUTORIZACION_REQUERIDA'));
    const siguiente = vi.fn();
    const completo = vi.fn();
    flujo.ejecutar(operacion, 'Autorizar').subscribe({ next: siguiente, complete: completo });
    expect(dialog.open).toHaveBeenCalledTimes(2);
    expect(siguiente).not.toHaveBeenCalled();
    expect(completo).toHaveBeenCalled();
  });

  it('notifica y propaga los demás errores sin abrir el diálogo', () => {
    const { flujo, dialog, notificacion } = preparar([]);
    const error = vi.fn();
    flujo.ejecutar(() => throwError(() => problema('MONTO_NO_COINCIDE', 'El total cambió')), 'Autorizar')
      .subscribe({ error });
    expect(dialog.open).not.toHaveBeenCalled();
    expect(notificacion.error).toHaveBeenCalledWith('El total cambió');
    expect(error).toHaveBeenCalled();
  });
});
