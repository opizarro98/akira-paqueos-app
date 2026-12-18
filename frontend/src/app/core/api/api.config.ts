import { environment } from '../../../environments/environment';

/**
 * Ruta base de la API, tomada del environment activo:
 * - desarrollo (`ng serve`): src/environments/environment.development.ts
 * - producción (Docker/Nginx): src/environments/environment.ts
 */
export const API = environment.apiUrl;
