/**
 * Configuración de producción (build de Docker servido por Nginx).
 * Nginx publica la API en el mismo origen, por eso la ruta es relativa.
 */
export const environment = {
  production: true,
  apiUrl: '/api',
};
