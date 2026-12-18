import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { contextoSilencioso } from '../http/http-context';
import { Pagina } from '../models/comun.models';
import { API } from './api.config';
import { Autorizacion } from './cajas.api';
import { CategoriaMetodoPago } from './catalogos.api';
import { EncabezadoImpresion, Ticket } from './tickets.api';

export type EstadoPago = 'CONFIRMADO' | 'ANULADO';

export interface DetallePagoRequest {
  metodoPagoId: number;
  monto: number;
  montoRecibido?: number | null;
  referencia?: string | null;
}

export interface PagoRequest {
  ticketId: number;
  descuentoId: number | null;
  detalles: DetallePagoRequest[];
  idempotencyKey: string;
  observaciones?: string | null;
}

export interface DetallePago {
  metodoPagoId: number;
  metodoPago: string;
  categoria: CategoriaMetodoPago;
  monto: number;
  montoRecibido: number | null;
  vuelto: number;
  referencia: string | null;
}

export interface Pago {
  id: number;
  numeroComprobante: string;
  ticketId: number;
  ticketNumero: string;
  placa: string;
  cajaId: number;
  cajaNumero: string;
  subtotal: number;
  descuentoCodigo: string | null;
  descuentoNombre: string | null;
  valorDescuento: number;
  descuentoAutorizadoPor: string | null;
  total: number;
  totalRecibido: number;
  vuelto: number;
  estado: EstadoPago;
  fechaPago: string;
  usuario: string;
  anuladoPor: string | null;
  anuladoEn: string | null;
  motivoAnulacion: string | null;
  detalles: DetallePago[];
}

export interface PagoResumen {
  id: number;
  numeroComprobante: string;
  ticketId: number;
  ticketNumero: string;
  placa: string;
  cajaNumero: string;
  subtotal: number;
  valorDescuento: number;
  total: number;
  estado: EstadoPago;
  fechaPago: string;
  usuario: string;
}

export interface Comprobante {
  pago: Pago;
  ticket: Ticket;
  encabezado: EncabezadoImpresion;
}

export interface FiltroPagos {
  cajaId?: number;
  ticketId?: number;
  estado?: EstadoPago;
  page?: number;
  size?: number;
}

@Injectable({ providedIn: 'root' })
export class PagosApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/pagos`;

  registrar(req: PagoRequest, autorizacion: Autorizacion | null): Observable<Comprobante> {
    return this.http.post<Comprobante>(this.url, { ...req, autorizacion }, { context: contextoSilencioso() });
  }

  listar(f: FiltroPagos): Observable<Pagina<PagoResumen>> {
    let params = new HttpParams().set('page', f.page ?? 0).set('size', f.size ?? 50);
    if (f.cajaId != null) params = params.set('cajaId', f.cajaId);
    if (f.ticketId != null) params = params.set('ticketId', f.ticketId);
    if (f.estado) params = params.set('estado', f.estado);
    return this.http.get<Pagina<PagoResumen>>(this.url, { params });
  }

  comprobante(id: number): Observable<Comprobante> {
    return this.http.get<Comprobante>(`${this.url}/${id}/comprobante`);
  }

  anular(id: number, motivo: string, autorizacion: Autorizacion | null): Observable<Pago> {
    return this.http.post<Pago>(`${this.url}/${id}/anular`, { motivo, autorizacion },
      { context: contextoSilencioso() });
  }
}
