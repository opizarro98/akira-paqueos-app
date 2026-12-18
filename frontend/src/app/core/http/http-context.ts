import { HttpContext, HttpContextToken } from '@angular/common/http';

/** La petición no lleva token ni dispara la renovación (login, refresh, recuperación). */
export const SIN_AUTENTICACION = new HttpContextToken<boolean>(() => false);

/** El componente maneja el error: el interceptor no muestra notificación. */
export const SIN_NOTIFICAR_ERROR = new HttpContextToken<boolean>(() => false);

export const contextoPublico = () => new HttpContext().set(SIN_AUTENTICACION, true).set(SIN_NOTIFICAR_ERROR, true);
export const contextoSilencioso = () => new HttpContext().set(SIN_NOTIFICAR_ERROR, true);
