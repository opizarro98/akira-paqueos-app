import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Requiere sesión iniciada; si debe cambiar la contraseña, lo envía a esa pantalla. */
export const autenticadoGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.autenticado()) {
    return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
  }
  if (auth.usuario()?.debeCambiarPassword && !state.url.startsWith('/cambiar-password')) {
    return router.createUrlTree(['/cambiar-password']);
  }
  return true;
};

/** Solo para usuarios sin sesión (login, recuperación). */
export const invitadoGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.autenticado() ? inject(Router).createUrlTree(['/']) : true;
};

/**
 * Requiere alguno de los permisos indicados en `data.permisos` para el parqueadero seleccionado.
 * Uso: { canActivate: [permisoGuard], data: { permisos: ['TARIFA_VER'] } }
 */
export const permisoGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const permisos = (route.data['permisos'] as string[] | undefined) ?? [];
  return auth.tienePermiso(...permisos) ? true : inject(Router).createUrlTree(['/sin-acceso']);
};
