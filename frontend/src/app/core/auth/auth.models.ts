export interface ParqueaderoAcceso {
  id: number;
  codigo: string;
  nombre: string;
  roles: string[];
  permisos: string[];
}

export interface UsuarioActual {
  id: number;
  username: string;
  nombres: string;
  apellidos: string;
  email: string;
  debeCambiarPassword: boolean;
  superAdmin: boolean;
  rolesGlobales: string[];
  permisosGlobales: string[];
  parqueaderos: ParqueaderoAcceso[];
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  usuario: UsuarioActual;
}

export interface SesionActiva {
  id: number;
  ip: string | null;
  userAgent: string | null;
  creadoEn: string;
  ultimoUso: string | null;
  expiraEn: string;
  actual: boolean;
}
