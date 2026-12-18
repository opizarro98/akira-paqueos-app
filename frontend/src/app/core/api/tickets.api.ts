import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Pagina } from '../models/comun.models';
import { API } from './api.config';

export type EstadoTicket = 'ACTIVO' | 'PAGADO' | 'FINALIZADO' | 'ANULADO';

export interface TicketResumen {
  id: number;
  numero: string;
  placa: string;
  tipoVehiculoId: number;
  tipoVehiculoNombre: string;
  tipoVehiculoIcono: string | null;
  tarifaNombre: string;
  espacioCodigo: string | null;
  estado: EstadoTicket;
  fechaIngreso: string;
  fechaSalida: string | null;
  minutosPermanencia: number | null;
  valorTotal: number | null;
  usuarioIngreso: string;
}

export interface Ticket {
  id: number;
  parqueaderoId: number;
  numero: string;
  codigoQr: string;
  placa: string;
  tipoVehiculoId: number;
  tipoVehiculoNombre: string;
  tipoVehiculoIcono: string | null;
  tarifaId: number;
  tarifaNombre: string;
  espacioId: number | null;
  espacioCodigo: string | null;
  estado: EstadoTicket;
  fechaIngreso: string;
  fechaSalida: string | null;
  minutosPermanencia: number | null;
  valorCalculado: number | null;
  valorDescuento: number;
  valorTotal: number | null;
  usuarioIngreso: string;
  usuarioSalida: string | null;
  observaciones: string | null;
  anuladoPor: string | null;
  anuladoEn: string | null;
  motivoAnulacion: string | null;
}

export interface EncabezadoImpresion {
  nombre: string;
  ruc: string | null;
  direccion: string;
  telefono: string | null;
  logoUrl: string | null;
  zonaHoraria: string;
  moneda: string;
  anchoMm: number;
  mostrarLogo: boolean;
  mostrarQr: boolean;
  mostrarBarras: boolean;
  mensaje: string | null;
  pie: string | null;
}

export interface ImpresionTicket {
  ticket: Ticket;
  encabezado: EncabezadoImpresion;
  tarifa: string[];
}

export interface LineaLiquidacion {
  concepto: string;
  minutos: number;
  unidades: number;
  valorUnidad: number;
  valor: number;
}

export interface Liquidacion {
  ticket: Ticket;
  fechaCalculo: string;
  minutos: number;
  enTolerancia: boolean;
  tarifaNombre: string;
  lineas: LineaLiquidacion[];
  subtotal: number;
  descuento: { id: number; codigo: string; nombre: string; tipo: string; valor: number; requiereAutorizacion: boolean } | null;
  valorDescuento: number;
  total: number;
  moneda: string;
}

export interface Ocupacion {
  capacidad: number;
  disponibles: number;
  ocupados: number;
  ticketsActivos: number;
  porTipo: { tipoVehiculoId: number; nombre: string; icono: string | null; vehiculos: number }[];
}

export interface FiltroTickets {
  estado?: EstadoTicket[];
  q?: string;
  desde?: string;
  hasta?: string;
  page?: number;
  size?: number;
  sort?: string;
}

@Injectable({ providedIn: 'root' })
export class TicketsApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/tickets`;

  ingresar(req: { placa: string; tipoVehiculoId: number; espacioId: number | null; observaciones: string | null }):
    Observable<ImpresionTicket> {
    return this.http.post<ImpresionTicket>(`${this.url}/ingreso`, req);
  }

  listar(f: FiltroTickets): Observable<Pagina<TicketResumen>> {
    let params = new HttpParams();
    f.estado?.forEach((e) => (params = params.append('estado', e)));
    for (const k of ['q', 'desde', 'hasta', 'page', 'size', 'sort'] as const) {
      const v = f[k];
      if (v !== undefined && v !== null && v !== '') {
        params = params.set(k, v);
      }
    }
    return this.http.get<Pagina<TicketResumen>>(this.url, { params });
  }

  ocupacion(): Observable<Ocupacion> {
    return this.http.get<Ocupacion>(`${this.url}/ocupacion`);
  }

  buscar(codigo: string): Observable<Ticket> {
    return this.http.get<Ticket>(`${this.url}/buscar`, { params: { codigo } });
  }

  obtener(id: number): Observable<Ticket> {
    return this.http.get<Ticket>(`${this.url}/${id}`);
  }

  liquidar(id: number, descuentoId?: number | null): Observable<Liquidacion> {
    const params = descuentoId ? new HttpParams().set('descuentoId', descuentoId) : undefined;
    return this.http.get<Liquidacion>(`${this.url}/${id}/liquidacion`, { params });
  }

  impresion(id: number, reimpresion = false): Observable<ImpresionTicket> {
    return this.http.get<ImpresionTicket>(`${this.url}/${id}/impresion`, { params: { reimpresion } });
  }

  salida(id: number, observaciones: string | null): Observable<Ticket> {
    return this.http.post<Ticket>(`${this.url}/${id}/salida`, { observaciones });
  }

  salidaAutorizada(id: number, motivo: string): Observable<Ticket> {
    return this.http.post<Ticket>(`${this.url}/${id}/salida-autorizada`, { motivo });
  }

  anular(id: number, motivo: string): Observable<Ticket> {
    return this.http.post<Ticket>(`${this.url}/${id}/anular`, { motivo });
  }
}
