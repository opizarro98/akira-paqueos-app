import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API } from './api.config';

export interface Parqueadero {
  id: number;
  empresaId: number;
  empresaNombre: string;
  codigo: string;
  nombreComercial: string;
  ruc: string | null;
  direccion: string;
  telefono: string | null;
  email: string | null;
  logoUrl: string | null;
  zonaHoraria: string;
  capacidadTotal: number;
  espaciosDisponibles: number;
  espaciosOcupados: number;
  activo: boolean;
}

export interface ParqueaderoRequest {
  empresaId: number;
  codigo: string;
  nombreComercial: string;
  ruc: string | null;
  direccion: string;
  telefono: string | null;
  email: string | null;
  logoUrl: string | null;
  zonaHoraria: string | null;
  capacidadTotal: number;
}

export interface ConfiguracionParqueadero {
  parqueaderoId?: number;
  abierto24h: boolean;
  horaApertura: string | null;
  horaCierre: string | null;
  toleranciaSalidaMin: number;
  prefijoTicket: string;
  prefijoComprobante: string;
  moneda: string;
  ticketAnchoMm: number;
  ticketMostrarLogo: boolean;
  ticketMostrarQr: boolean;
  ticketMostrarBarras: boolean;
  ticketMensaje: string | null;
  ticketPie: string | null;
}

export type EstadoEspacio = 'LIBRE' | 'OCUPADO' | 'RESERVADO' | 'INHABILITADO';

export interface Espacio {
  id: number;
  parqueaderoId: number;
  codigo: string;
  tipoVehiculoId: number | null;
  tipoVehiculoNombre: string | null;
  nivel: string | null;
  estado: EstadoEspacio;
  activo: boolean;
}

export interface GenerarEspaciosRequest {
  prefijo: string;
  cantidad: number;
  numeroInicial: number | null;
  tipoVehiculoId: number | null;
  nivel: string | null;
}

@Injectable({ providedIn: 'root' })
export class ParqueaderosApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/parqueaderos`;

  listar(): Observable<Parqueadero[]> {
    return this.http.get<Parqueadero[]>(this.url);
  }

  obtener(id: number): Observable<Parqueadero> {
    return this.http.get<Parqueadero>(`${this.url}/${id}`);
  }

  crear(req: ParqueaderoRequest): Observable<Parqueadero> {
    return this.http.post<Parqueadero>(this.url, req);
  }

  actualizar(id: number, req: ParqueaderoRequest): Observable<Parqueadero> {
    return this.http.put<Parqueadero>(`${this.url}/${id}`, req);
  }

  cambiarEstado(id: number, activo: boolean): Observable<Parqueadero> {
    return this.http.patch<Parqueadero>(`${this.url}/${id}/estado`, null, { params: new HttpParams().set('activo', activo) });
  }

  configuracion(id: number): Observable<ConfiguracionParqueadero> {
    return this.http.get<ConfiguracionParqueadero>(`${this.url}/${id}/configuracion`);
  }

  guardarConfiguracion(id: number, req: ConfiguracionParqueadero): Observable<ConfiguracionParqueadero> {
    return this.http.put<ConfiguracionParqueadero>(`${this.url}/${id}/configuracion`, req);
  }

  espacios(id: number): Observable<Espacio[]> {
    return this.http.get<Espacio[]>(`${this.url}/${id}/espacios`);
  }

  generarEspacios(id: number, req: GenerarEspaciosRequest): Observable<Espacio[]> {
    return this.http.post<Espacio[]>(`${this.url}/${id}/espacios/generar`, req);
  }

  cambiarEstadoEspacio(id: number, espacioId: number, estado: EstadoEspacio): Observable<Espacio> {
    return this.http.patch<Espacio>(`${this.url}/${id}/espacios/${espacioId}/estado`, { estado });
  }
}
