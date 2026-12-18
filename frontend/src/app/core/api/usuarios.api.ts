import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { SesionActiva } from '../auth/auth.models';
import { Pagina } from '../models/comun.models';
import { API } from './api.config';

export interface AsignacionRol {
  rolId: number;
  parqueaderoId: number | null;
}

export interface RolAsignado {
  id: number;
  rolId: number;
  rolCodigo: string;
  rolNombre: string;
  parqueaderoId: number | null;
  parqueaderoNombre: string | null;
  activo: boolean;
}

export interface UsuarioResumen {
  id: number;
  username: string;
  email: string;
  nombres: string;
  apellidos: string;
  activo: boolean;
  bloqueado: boolean;
  ultimoAcceso: string | null;
}

export interface Usuario extends UsuarioResumen {
  identificacion: string | null;
  telefono: string | null;
  intentosFallidos: number;
  debeCambiarPassword: boolean;
  creadoEn: string;
  roles: RolAsignado[];
}

export interface CrearUsuarioRequest {
  username: string;
  email: string;
  nombres: string;
  apellidos: string;
  identificacion: string | null;
  telefono: string | null;
  password: string;
  debeCambiarPassword: boolean;
  roles: AsignacionRol[];
}

export type ActualizarUsuarioRequest = Pick<CrearUsuarioRequest, 'email' | 'nombres' | 'apellidos' | 'identificacion' | 'telefono'>;

@Injectable({ providedIn: 'root' })
export class UsuariosApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/usuarios`;

  buscar(q: string, pagina: number, tamano: number, orden = 'username,asc'): Observable<Pagina<UsuarioResumen>> {
    let params = new HttpParams().set('page', pagina).set('size', tamano).set('sort', orden);
    if (q) {
      params = params.set('q', q);
    }
    return this.http.get<Pagina<UsuarioResumen>>(this.url, { params });
  }

  obtener(id: number): Observable<Usuario> {
    return this.http.get<Usuario>(`${this.url}/${id}`);
  }

  crear(req: CrearUsuarioRequest): Observable<Usuario> {
    return this.http.post<Usuario>(this.url, req);
  }

  actualizar(id: number, req: ActualizarUsuarioRequest): Observable<Usuario> {
    return this.http.put<Usuario>(`${this.url}/${id}`, req);
  }

  asignarRoles(id: number, roles: AsignacionRol[]): Observable<Usuario> {
    return this.http.put<Usuario>(`${this.url}/${id}/roles`, { roles });
  }

  cambiarEstado(id: number, activo: boolean): Observable<Usuario> {
    return this.http.patch<Usuario>(`${this.url}/${id}/estado`, null, { params: new HttpParams().set('activo', activo) });
  }

  desbloquear(id: number): Observable<Usuario> {
    return this.http.post<Usuario>(`${this.url}/${id}/desbloquear`, null);
  }

  restablecerPassword(id: number, nuevaPassword: string): Observable<void> {
    return this.http.post<void>(`${this.url}/${id}/password`, { nuevaPassword });
  }

  sesiones(id: number): Observable<SesionActiva[]> {
    return this.http.get<SesionActiva[]>(`${this.url}/${id}/sesiones`);
  }

  cerrarSesiones(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}/sesiones`);
  }
}
