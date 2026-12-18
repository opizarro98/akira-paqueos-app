import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API } from './api.config';

export type TipoDescuento = 'PORCENTAJE' | 'MONTO_FIJO' | 'MINUTOS_GRATIS';

export interface Descuento {
  id: number;
  parqueaderoId: number | null;
  codigo: string;
  nombre: string;
  tipo: TipoDescuento;
  valor: number;
  requiereAutorizacion: boolean;
  vigenteDesde: string | null;
  vigenteHasta: string | null;
  activo: boolean;
}

export type DescuentoRequest = Omit<Descuento, 'id' | 'activo'>;

@Injectable({ providedIn: 'root' })
export class DescuentosApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/descuentos`;

  listar(parqueaderoId?: number): Observable<Descuento[]> {
    const params = parqueaderoId ? new HttpParams().set('parqueaderoId', parqueaderoId) : undefined;
    return this.http.get<Descuento[]>(this.url, { params });
  }

  guardar(req: DescuentoRequest, id?: number): Observable<Descuento> {
    return id ? this.http.put<Descuento>(`${this.url}/${id}`, req) : this.http.post<Descuento>(this.url, req);
  }

  cambiarEstado(id: number, activo: boolean): Observable<Descuento> {
    return this.http.patch<Descuento>(`${this.url}/${id}/estado`, null, { params: new HttpParams().set('activo', activo) });
  }
}
