import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API } from './api.config';

export interface TipoVehiculo {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string | null;
  icono: string | null;
  orden: number;
  activo: boolean;
}

export type CategoriaMetodoPago = 'EFECTIVO' | 'TARJETA' | 'TRANSFERENCIA' | 'OTRO';

export interface MetodoPago {
  id: number;
  codigo: string;
  nombre: string;
  categoria: CategoriaMetodoPago;
  requiereReferencia: boolean;
  permiteVuelto: boolean;
  orden: number;
  activo: boolean;
}

export type TipoDato = 'STRING' | 'INTEGER' | 'DECIMAL' | 'BOOLEAN' | 'JSON';

export interface Parametro {
  id: number;
  parqueaderoId: number | null;
  clave: string;
  valor: string;
  tipoDato: TipoDato;
  descripcion: string | null;
  editable: boolean;
}

@Injectable({ providedIn: 'root' })
export class CatalogosApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/catalogos`;

  tiposVehiculo(soloActivos = true): Observable<TipoVehiculo[]> {
    return this.http.get<TipoVehiculo[]>(`${this.url}/tipos-vehiculo`, { params: { soloActivos } });
  }

  guardarTipo(req: Omit<TipoVehiculo, 'id' | 'activo'>, id?: number): Observable<TipoVehiculo> {
    return id
      ? this.http.put<TipoVehiculo>(`${this.url}/tipos-vehiculo/${id}`, req)
      : this.http.post<TipoVehiculo>(`${this.url}/tipos-vehiculo`, req);
  }

  estadoTipo(id: number, activo: boolean): Observable<TipoVehiculo> {
    return this.http.patch<TipoVehiculo>(`${this.url}/tipos-vehiculo/${id}/estado`, null, {
      params: new HttpParams().set('activo', activo),
    });
  }

  metodosPago(soloActivos = true): Observable<MetodoPago[]> {
    return this.http.get<MetodoPago[]>(`${this.url}/metodos-pago`, { params: { soloActivos } });
  }

  guardarMetodo(req: Omit<MetodoPago, 'id' | 'activo'>, id?: number): Observable<MetodoPago> {
    return id
      ? this.http.put<MetodoPago>(`${this.url}/metodos-pago/${id}`, req)
      : this.http.post<MetodoPago>(`${this.url}/metodos-pago`, req);
  }

  estadoMetodo(id: number, activo: boolean): Observable<MetodoPago> {
    return this.http.patch<MetodoPago>(`${this.url}/metodos-pago/${id}/estado`, null, {
      params: new HttpParams().set('activo', activo),
    });
  }

  parametros(parqueaderoId?: number): Observable<Parametro[]> {
    const params = parqueaderoId ? new HttpParams().set('parqueaderoId', parqueaderoId) : undefined;
    return this.http.get<Parametro[]>(`${API}/configuraciones`, { params });
  }

  guardarParametro(clave: string, valor: string, parqueaderoId?: number): Observable<Parametro> {
    const params = parqueaderoId ? new HttpParams().set('parqueaderoId', parqueaderoId) : undefined;
    return this.http.put<Parametro>(`${API}/configuraciones/${encodeURIComponent(clave)}`, { valor }, { params });
  }
}
