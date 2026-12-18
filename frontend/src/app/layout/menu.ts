import { P } from '../core/auth/permisos';

export interface ItemMenu {
  etiqueta: string;
  icono: string;
  ruta: string;
  permisos: string[];
  /** Solo se marca activo en la ruta exacta (no en sus subrutas). */
  exacto?: boolean;
}

export interface GrupoMenu {
  titulo: string;
  items: ItemMenu[];
}

/** Menú lateral. Cada ítem se muestra solo si el usuario tiene alguno de sus permisos. */
export const MENU: GrupoMenu[] = [
  {
    titulo: 'Operación',
    items: [
      { etiqueta: 'Dashboard', icono: 'dashboard', ruta: '/dashboard', permisos: [P.DASHBOARD_VER] },
      { etiqueta: 'Ingreso de vehículos', icono: 'login', ruta: '/operacion/ingreso', permisos: [P.TICKET_INGRESAR] },
      { etiqueta: 'Vehículos estacionados', icono: 'local_parking', ruta: '/operacion/estacionados', permisos: [P.TICKET_VER] },
      { etiqueta: 'Salida y cobro', icono: 'point_of_sale', ruta: '/operacion/salida', permisos: [P.TICKET_SALIDA, P.PAGO_REGISTRAR] },
      { etiqueta: 'Mi caja', icono: 'account_balance_wallet', ruta: '/caja', permisos: [P.CAJA_OPERAR], exacto: true },
      { etiqueta: 'Historial de cajas', icono: 'history', ruta: '/caja/historial', permisos: [P.CAJA_OPERAR, P.CAJA_SUPERVISAR] },
    ],
  },
  {
    titulo: 'Análisis',
    items: [
      { etiqueta: 'Reportes', icono: 'bar_chart', ruta: '/reportes', permisos: [P.REPORTE_VER] },
      { etiqueta: 'Auditoría', icono: 'policy', ruta: '/auditoria', permisos: [P.AUDITORIA_VER] },
    ],
  },
  {
    titulo: 'Configuración',
    items: [
      { etiqueta: 'Tarifas', icono: 'sell', ruta: '/config/tarifas', permisos: [P.TARIFA_VER] },
      { etiqueta: 'Descuentos', icono: 'percent', ruta: '/config/descuentos', permisos: [P.DESCUENTO_GESTIONAR] },
      { etiqueta: 'Catálogos', icono: 'category', ruta: '/config/catalogos', permisos: [P.CONFIG_GESTIONAR] },
      { etiqueta: 'Parámetros', icono: 'tune', ruta: '/config/parametros', permisos: [P.CONFIG_GESTIONAR] },
    ],
  },
  {
    titulo: 'Administración',
    items: [
      { etiqueta: 'Parqueaderos', icono: 'garage', ruta: '/admin/parqueaderos', permisos: [P.PARQUEADERO_GESTIONAR] },
      { etiqueta: 'Empresas', icono: 'business', ruta: '/admin/empresas', permisos: [P.EMPRESA_GESTIONAR] },
      { etiqueta: 'Usuarios', icono: 'group', ruta: '/admin/usuarios', permisos: [P.USUARIO_VER] },
      { etiqueta: 'Roles y permisos', icono: 'admin_panel_settings', ruta: '/admin/roles', permisos: [P.ROL_GESTIONAR] },
    ],
  },
];
