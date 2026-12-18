import { Routes } from '@angular/router';
import { autenticadoGuard, invitadoGuard, permisoGuard } from './core/auth/guards';
import { P } from './core/auth/permisos';
import { Shell } from './layout/shell';

const enConstruccion = (titulo: string, icono: string, fase: string, permisos: string[]) => ({
  loadComponent: () => import('./shared/en-construccion/en-construccion').then((m) => m.EnConstruccion),
  canActivate: [permisoGuard],
  data: { titulo, icono, fase, permisos },
});

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [invitadoGuard],
    loadComponent: () => import('./features/auth/login').then((m) => m.Login),
  },
  {
    path: 'olvide-password',
    canActivate: [invitadoGuard],
    loadComponent: () => import('./features/auth/olvide-password').then((m) => m.OlvidePassword),
  },
  {
    path: 'restablecer-password',
    loadComponent: () => import('./features/auth/restablecer-password').then((m) => m.RestablecerPassword),
  },
  {
    path: 'cambiar-password',
    canActivate: [autenticadoGuard],
    loadComponent: () => import('./features/auth/cambiar-password').then((m) => m.CambiarPassword),
  },
  {
    path: '',
    component: Shell,
    canActivate: [autenticadoGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        loadComponent: () => import('./features/dashboard/inicio').then((m) => m.Inicio),
      },
      {
        path: 'perfil',
        loadComponent: () => import('./features/perfil/perfil').then((m) => m.Perfil),
      },
      {
        path: 'operacion/ingreso',
        canActivate: [permisoGuard],
        data: { permisos: [P.TICKET_INGRESAR] },
        loadComponent: () => import('./features/operacion/ingreso').then((m) => m.Ingreso),
      },
      {
        path: 'operacion/estacionados',
        canActivate: [permisoGuard],
        data: { permisos: [P.TICKET_VER] },
        loadComponent: () => import('./features/operacion/estacionados').then((m) => m.Estacionados),
      },
      {
        path: 'operacion/salida',
        canActivate: [permisoGuard],
        data: { permisos: [P.TICKET_SALIDA, P.PAGO_REGISTRAR] },
        loadComponent: () => import('./features/operacion/salida').then((m) => m.Salida),
      },
      {
        path: 'caja',
        canActivate: [permisoGuard],
        data: { permisos: [P.CAJA_OPERAR, P.CAJA_SUPERVISAR] },
        loadComponent: () => import('./features/caja/caja').then((m) => m.Caja),
      },
      {
        path: 'caja/historial',
        canActivate: [permisoGuard],
        data: { permisos: [P.CAJA_OPERAR, P.CAJA_SUPERVISAR] },
        loadComponent: () => import('./features/caja/cajas-historial').then((m) => m.CajasHistorial),
      },
      {
        path: 'caja/:id',
        canActivate: [permisoGuard],
        data: { permisos: [P.CAJA_OPERAR, P.CAJA_SUPERVISAR] },
        loadComponent: () => import('./features/caja/caja-detalle').then((m) => m.CajaDetalleRuta),
      },
      { path: 'reportes', ...enConstruccion('Reportes', 'bar_chart', 'Fase 6', [P.REPORTE_VER]) },
      { path: 'auditoria', ...enConstruccion('Auditoría', 'policy', 'Fase 6', [P.AUDITORIA_VER]) },
      {
        path: 'config/tarifas',
        canActivate: [permisoGuard],
        data: { permisos: [P.TARIFA_VER] },
        loadComponent: () => import('./features/config/tarifas/tarifas-lista').then((m) => m.TarifasLista),
      },
      {
        path: 'config/tarifas/nueva',
        canActivate: [permisoGuard],
        data: { permisos: [P.TARIFA_GESTIONAR] },
        loadComponent: () => import('./features/config/tarifas/tarifa-form').then((m) => m.TarifaForm),
      },
      {
        path: 'config/tarifas/:id',
        canActivate: [permisoGuard],
        data: { permisos: [P.TARIFA_VER] },
        loadComponent: () => import('./features/config/tarifas/tarifa-form').then((m) => m.TarifaForm),
      },
      {
        path: 'config/descuentos',
        canActivate: [permisoGuard],
        data: { permisos: [P.DESCUENTO_GESTIONAR] },
        loadComponent: () => import('./features/config/descuentos/descuentos').then((m) => m.Descuentos),
      },
      {
        path: 'config/catalogos',
        canActivate: [permisoGuard],
        data: { permisos: [P.CONFIG_GESTIONAR] },
        loadComponent: () => import('./features/config/catalogos/catalogos').then((m) => m.Catalogos),
      },
      {
        path: 'config/parametros',
        canActivate: [permisoGuard],
        data: { permisos: [P.CONFIG_GESTIONAR] },
        loadComponent: () => import('./features/config/parametros/parametros').then((m) => m.Parametros),
      },
      {
        path: 'admin/empresas',
        canActivate: [permisoGuard],
        data: { permisos: [P.EMPRESA_GESTIONAR] },
        loadComponent: () => import('./features/admin/empresas/empresas').then((m) => m.Empresas),
      },
      {
        path: 'admin/parqueaderos',
        canActivate: [permisoGuard],
        data: { permisos: [P.PARQUEADERO_GESTIONAR] },
        loadComponent: () => import('./features/admin/parqueaderos/parqueaderos-lista').then((m) => m.ParqueaderosLista),
      },
      {
        path: 'admin/parqueaderos/nuevo',
        canActivate: [permisoGuard],
        data: { permisos: [P.PARQUEADERO_GESTIONAR] },
        loadComponent: () => import('./features/admin/parqueaderos/parqueadero-detalle').then((m) => m.ParqueaderoDetalle),
      },
      {
        path: 'admin/parqueaderos/:id',
        canActivate: [permisoGuard],
        data: { permisos: [P.PARQUEADERO_GESTIONAR] },
        loadComponent: () => import('./features/admin/parqueaderos/parqueadero-detalle').then((m) => m.ParqueaderoDetalle),
      },
      {
        path: 'admin/usuarios',
        canActivate: [permisoGuard],
        data: { permisos: [P.USUARIO_VER] },
        loadComponent: () => import('./features/admin/usuarios/usuarios-lista').then((m) => m.UsuariosLista),
      },
      {
        path: 'admin/usuarios/nuevo',
        canActivate: [permisoGuard],
        data: { permisos: [P.USUARIO_GESTIONAR] },
        loadComponent: () => import('./features/admin/usuarios/usuario-detalle').then((m) => m.UsuarioDetalle),
      },
      {
        path: 'admin/usuarios/:id',
        canActivate: [permisoGuard],
        data: { permisos: [P.USUARIO_VER] },
        loadComponent: () => import('./features/admin/usuarios/usuario-detalle').then((m) => m.UsuarioDetalle),
      },
      {
        path: 'admin/roles',
        canActivate: [permisoGuard],
        data: { permisos: [P.ROL_GESTIONAR] },
        loadComponent: () => import('./features/admin/roles/roles').then((m) => m.Roles),
      },
      {
        path: 'sin-acceso',
        loadComponent: () => import('./shared/sin-acceso').then((m) => m.SinAcceso),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
