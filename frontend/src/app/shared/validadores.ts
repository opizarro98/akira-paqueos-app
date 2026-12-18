import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Misma política que el backend: 8+ caracteres con letras y números. */
export const PATRON_PASSWORD = /^(?=.*[A-Za-z])(?=.*\d).{8,100}$/;
export const MENSAJE_PASSWORD = 'Mínimo 8 caracteres, con letras y números';

/** Valida que dos controles del grupo coincidan (p. ej. contraseña y confirmación). */
export function coinciden(campo: string, confirmacion: string): ValidatorFn {
  return (grupo: AbstractControl): ValidationErrors | null => {
    const a = grupo.get(campo)?.value;
    const b = grupo.get(confirmacion)?.value;
    return a && b && a !== b ? { noCoinciden: true } : null;
  };
}
