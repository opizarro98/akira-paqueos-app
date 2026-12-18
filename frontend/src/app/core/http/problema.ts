import { HttpErrorResponse } from '@angular/common/http';
import { AbstractControl, FormGroup } from '@angular/forms';
import { ProblemaApi } from '../models/comun.models';

export function problemaDe(error: unknown): ProblemaApi | null {
  if (error instanceof HttpErrorResponse && error.error && typeof error.error === 'object' && 'detail' in error.error) {
    return error.error as ProblemaApi;
  }
  return null;
}

export function mensajeDeError(error: unknown): string {
  if (error instanceof HttpErrorResponse && error.status === 0) {
    return 'No hay conexión con el servidor';
  }
  return problemaDe(error)?.detail ?? 'Ocurrió un error inesperado';
}

/** Marca en el formulario los errores por campo devueltos por el backend (400). */
export function aplicarErroresServidor(form: FormGroup, error: unknown): void {
  const errores = problemaDe(error)?.errores;
  if (!errores) {
    return;
  }
  for (const [campo, mensaje] of Object.entries(errores)) {
    const control: AbstractControl | null = form.get(campo);
    if (control) {
      control.setErrors({ ...(control.errors ?? {}), servidor: mensaje });
      control.markAsTouched();
    }
  }
}
