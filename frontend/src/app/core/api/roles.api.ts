import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API } from './api.config';

export type AlcanceRol = 'GLOBAL' | 'PARQUEADERO';

export interface Rol {
  id: number;
  codigo: string;
  nombre: string;
  descripcion: string | null;
  alcance: AlcanceRol;
  sistema: boolean;
  activo: boolean;
  permisos: string[];
}

export interface PermisoInfo {
  id: number;
  codigo: string;
  nombre: string;
  modulo: string;
  descripcion: string | null;
}

export interface RolRequest {
  codigo: string;
  nombre: string;
  descripcion: string | null;
  alcance: AlcanceRol;
  permisos: string[];
}

@Injectable({ providedIn: 'root' })
export class RolesApi {
  private readonly http = inject(HttpClient);

  listar(): Observable<Rol[]> {
    return this.http.get<Rol[]>(`${API}/roles`);
  }

  permisos(): Observable<PermisoInfo[]> {
    return this.http.get<PermisoInfo[]>(`${API}/permisos`);
  }

  crear(req: RolRequest): Observable<Rol> {
    return this.http.post<Rol>(`${API}/roles`, req);
  }

  actualizar(id: number, req: RolRequest): Observable<Rol> {
    return this.http.put<Rol>(`${API}/roles/${id}`, req);
  }

  cambiarEstado(id: number, activo: boolean): Observable<Rol> {
    return this.http.patch<Rol>(`${API}/roles/${id}/estado`, null, { params: new HttpParams().set('activo', activo) });
  }
}
