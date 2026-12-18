import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API } from './api.config';

export interface Empresa {
  id: number;
  razonSocial: string;
  nombreComercial: string;
  ruc: string;
  direccion: string | null;
  telefono: string | null;
  email: string | null;
  logoUrl: string | null;
  activo: boolean;
  creadoEn: string;
}

export type EmpresaRequest = Omit<Empresa, 'id' | 'activo' | 'creadoEn'>;

@Injectable({ providedIn: 'root' })
export class EmpresasApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/empresas`;

  listar(): Observable<Empresa[]> {
    return this.http.get<Empresa[]>(this.url);
  }

  crear(req: EmpresaRequest): Observable<Empresa> {
    return this.http.post<Empresa>(this.url, req);
  }

  actualizar(id: number, req: EmpresaRequest): Observable<Empresa> {
    return this.http.put<Empresa>(`${this.url}/${id}`, req);
  }

  cambiarEstado(id: number, activo: boolean): Observable<Empresa> {
    return this.http.patch<Empresa>(`${this.url}/${id}/estado`, null, { params: new HttpParams().set('activo', activo) });
  }
}
