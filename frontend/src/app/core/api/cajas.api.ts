import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { contextoSilencioso } from '../http/http-context';
import { Pagina } from '../models/comun.models';
import { API } from './api.config';
import { CategoriaMetodoPago } from './catalogos.api';
import { EncabezadoImpresion } from './tickets.api';

export type EstadoCaja = 'ABIERTA' | 'CERRADA';
export type TipoMovimiento = 'INGRESO_COBRO' | 'INGRESO_MANUAL' | 'EGRESO' | 'RETIRO' | 'GASTO_OPERATIVO'
  | 'AJUSTE' | 'REVERSO';
export type Naturaleza = 'ENTRADA' | 'SALIDA';

/** Credenciales de un supervisor que autoriza una operación. */
export interface Autorizacion {
  usuario: string;
  password: string;
}

export interface Caja {
  id: number;
  parqueaderoId: number;
  numero: string;
  usuarioId: number;
  usuario: string;
  usuarioNombre: string;
  estado: EstadoCaja;
  fechaApertura: string;
  montoInicial: number;
  observacionesApertura: string | null;
  fechaCierre: string | null;
}

export interface ResumenCaja {
  saldoInicial: number;
  totalEfectivo: number;
  totalTarjeta: number;
  totalTransferencia: number;
  totalOtros: number;
  totalCobrado: number;
  totalIngresosManuales: number;
  totalEgresos: number;
  totalGastos: number;
  totalRetiros: number;
  totalAjustes: number;
  saldoEsperado: number;
  cantidadPagos: number;
  cantidadMovimientos: number;
}

export interface CierreCaja {
  id: number;
  saldoInicial: number;
  totalEfectivo: number;
  totalTarjeta: number;
  totalTransferencia: number;
  totalOtros: number;
  totalIngresosManuales: number;
  totalEgresos: number;
  totalRetiros: number;
  totalAjustes: number;
  saldoEsperado: number;
  saldoDeclarado: number;
  diferencia: number;
  detalleArqueo: Record<string, number> | null;
  cantidadTickets: number;
  observaciones: string | null;
  usuario: string;
  supervisadoPor: string | null;
  fechaCierre: string;
}

export interface CajaDetalle {
  caja: Caja;
  resumen: ResumenCaja;
  cierre: CierreCaja | null;
  diferenciaTolerada: number;
  encabezado: EncabezadoImpresion;
}

export interface CajaHistorial {
  id: number;
  numero: string;
  usuario: string;
  usuarioNombre: string;
  estado: EstadoCaja;
  fechaApertura: string;
  fechaCierre: string | null;
  montoInicial: number;
  saldoEsperado: number | null;
  saldoDeclarado: number | null;
  diferencia: number | null;
  cantidadTickets: number | null;
}

export interface MovimientoCaja {
  id: number;
  tipo: TipoMovimiento;
  naturaleza: Naturaleza;
  metodoPago: string;
  categoria: CategoriaMetodoPago;
  monto: number;
  pagoId: number | null;
  numeroComprobante: string | null;
  concepto: string;
  referencia: string | null;
  movimientoRevertidoId: number | null;
  revertido: boolean;
  usuario: string;
  autorizadoPor: string | null;
  fecha: string;
}

export interface MovimientoRequest {
  tipo: TipoMovimiento;
  naturaleza?: Naturaleza | null;
  monto: number;
  concepto: string;
  referencia?: string | null;
}

export interface CierreRequest {
  cajaId?: number | null;
  saldoDeclarado: number;
  detalleArqueo?: Record<string, number> | null;
  observaciones?: string | null;
}

export interface FiltroCajas {
  estado?: EstadoCaja | null;
  desde?: string | null;
  hasta?: string | null;
  page?: number;
  size?: number;
}

export const TIPOS_MOVIMIENTO: Record<TipoMovimiento, string> = {
  INGRESO_COBRO: 'Cobro',
  INGRESO_MANUAL: 'Ingreso manual',
  EGRESO: 'Egreso',
  RETIRO: 'Retiro',
  GASTO_OPERATIVO: 'Gasto operativo',
  AJUSTE: 'Ajuste',
  REVERSO: 'Reverso',
};

/**
 * Sesiones de caja. Las operaciones que pueden requerir autorización usan el contexto
 * silencioso: el error lo maneja {@link AutorizacionFlujo}.
 */
@Injectable({ providedIn: 'root' })
export class CajasApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${API}/cajas`;

  /** Caja abierta del usuario o null (204). */
  actual(): Observable<CajaDetalle | null> {
    return this.http.get<CajaDetalle | null>(`${this.url}/actual`);
  }

  abrir(montoInicial: number, observaciones: string | null): Observable<CajaDetalle> {
    return this.http.post<CajaDetalle>(`${this.url}/apertura`, { montoInicial, observaciones });
  }

  obtener(id: number): Observable<CajaDetalle> {
    return this.http.get<CajaDetalle>(`${this.url}/${id}`);
  }

  listar(f: FiltroCajas): Observable<Pagina<CajaHistorial>> {
    let params = new HttpParams().set('page', f.page ?? 0).set('size', f.size ?? 20);
    if (f.estado) params = params.set('estado', f.estado);
    if (f.desde) params = params.set('desde', f.desde);
    if (f.hasta) params = params.set('hasta', f.hasta);
    return this.http.get<Pagina<CajaHistorial>>(this.url, { params });
  }

  movimientos(cajaId: number): Observable<MovimientoCaja[]> {
    return this.http.get<MovimientoCaja[]>(`${this.url}/movimientos`, { params: { cajaId } });
  }

  registrarMovimiento(req: MovimientoRequest, autorizacion: Autorizacion | null): Observable<MovimientoCaja> {
    return this.http.post<MovimientoCaja>(`${this.url}/movimientos`, { ...req, autorizacion },
      { context: contextoSilencioso() });
  }

  revertir(movimientoId: number, motivo: string, autorizacion: Autorizacion | null): Observable<MovimientoCaja> {
    return this.http.post<MovimientoCaja>(`${this.url}/movimientos/${movimientoId}/reverso`,
      { motivo, autorizacion }, { context: contextoSilencioso() });
  }

  cerrar(req: CierreRequest, autorizacion: Autorizacion | null): Observable<CajaDetalle> {
    return this.http.post<CajaDetalle>(`${this.url}/cierre`, { ...req, autorizacion },
      { context: contextoSilencioso() });
  }
}
