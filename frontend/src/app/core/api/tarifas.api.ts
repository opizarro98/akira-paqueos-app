import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API } from './api.config';

export type TipoRegla = 'TRAMO' | 'NOCTURNA' | 'DIARIA' | 'ESPECIAL';
export type Redondeo = 'ARRIBA' | 'ABAJO' | 'PROPORCIONAL';

export interface DetalleTarifa {
  id?: number;
  tipoRegla: TipoRegla;
  orden: number;
  minutosDesde: number;
  minutosHasta: number | null;
  unidadMinutos: number;
  valorUnidad: number;
  redondeo: Redondeo;
  horaInicio: string | null;
  horaFin: string | null;
  diasSemana: string | null;
  descripcion: string | null;
}

export interface TarifaResumen {
  id: number;
  parqueaderoId: number;
  tipoVehiculoId: number;
  tipoVehiculoNombre: string;
  nombre: string;
  vigenteDesde: string;
  vigenteHasta: string | null;
  activo: boolean;
  vigente: boolean;
}

export interface Tarifa {
  id: number;
  parqueaderoId: number;
  tipoVehiculoId: number;
  tipoVehiculoCodigo: string;
  tipoVehiculoNombre: string;
  nombre: string;
  descripcion: string | null;
  toleranciaMinutos: number;
  valorMinimo: number;
  topeDiario: number | null;
  vigenteDesde: string;
  vigenteHasta: string | null;
  activo: boolean;
  vigente: boolean;
  enUso: boolean;
  detalles: DetalleTarifa[];
}

export interface TarifaRequest {
  parqueaderoId: number;
  tipoVehiculoId: number;
  nombre: string;
  descripcion: string | null;
  toleranciaMinutos: number;
  valorMinimo: number;
  topeDiario: number | null;
  vigenteDesde: string | null;
  vigenteHasta: string | null;
  detalles: DetalleTarifa[];
}

@Injectable({ providedIn: 'root' })
export class TarifasApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/tarifas`;

  listar(parqueaderoId: number): Observable<TarifaResumen[]> {
    return this.http.get<TarifaResumen[]>(this.url, { params: { parqueaderoId } });
  }

  obtener(id: number): Observable<Tarifa> {
    return this.http.get<Tarifa>(`${this.url}/${id}`);
  }

  crear(req: TarifaRequest): Observable<Tarifa> {
    return this.http.post<Tarifa>(this.url, req);
  }

  actualizar(id: number, req: TarifaRequest): Observable<Tarifa> {
    return this.http.put<Tarifa>(`${this.url}/${id}`, req);
  }

  cambiarEstado(id: number, activo: boolean): Observable<Tarifa> {
    return this.http.patch<Tarifa>(`${this.url}/${id}/estado`, null, { params: new HttpParams().set('activo', activo) });
  }
}
