/**
 * Configuración de desarrollo (`ng serve` / `npm start`).
 * Apunta directo al backend levantado en local; el origen del front
 * (http://localhost:FRONTEND_PORT) debe estar en CORS_ALLOWED_ORIGINS del backend.
 */
export const environment = {
  production: false,
  apiUrl: 'http://localhost:8180/api',
};
