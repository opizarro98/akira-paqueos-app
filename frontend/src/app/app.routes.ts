import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./features/inicio/estado-sistema').then((m) => m.EstadoSistema),
  },
  { path: '**', redirectTo: '' },
];
