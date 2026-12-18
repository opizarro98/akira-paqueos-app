/** Respuesta paginada del backend (PaginaResponse). */
export interface Pagina<T> {
  contenido: T[];
  pagina: number;
  tamano: number;
  totalElementos: number;
  totalPaginas: number;
}

/** Error RFC 9457 (ProblemDetail) devuelto por el backend. */
export interface ProblemaApi {
  status: number;
  title: string;
  detail: string;
  codigo?: string;
  errores?: Record<string, string>;
}
