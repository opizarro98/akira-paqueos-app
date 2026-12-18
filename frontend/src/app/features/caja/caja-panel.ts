import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { MatTooltipModule } from '@angular/material/tooltip';
import { CajaDetalle, CajasApi, MovimientoCaja, TIPOS_MOVIMIENTO } from '../../core/api/cajas.api';
import { PagoResumen, PagosApi } from '../../core/api/pagos.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { AutorizacionFlujo } from '../../core/ui/autorizacion.service';
import { ImpresionService } from '../../core/ui/impresion.service';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { EstadoChip } from '../../shared/estado-chip/estado-chip';
import { MotivoDialogo } from '../operacion/motivo-dialogo';
import { CierreDialogo, DatosCierre } from './cierre-dialogo';
import { MovimientoDialogo } from './movimiento-dialogo';

/**
 * Vista de una sesión de caja: totales, arqueo (si está cerrada), movimientos y cobros.
 * Las acciones dependen del estado, de si la caja es del usuario y de sus permisos.
 */
@Component({
  selector: 'app-caja-panel',
  imports: [CurrencyPipe, DatePipe, MatButtonModule, MatIconModule, MatTableModule, MatTabsModule, MatTooltipModule,
    EstadoChip],
  templateUrl: './caja-panel.html',
  styleUrl: './caja-panel.scss',
})
export class CajaPanel {
  readonly detalle = input.required<CajaDetalle>();
  /** La caja cambió (movimiento, anulación): el contenedor debe recargarla. */
  readonly cambio = output<void>();
  /** La caja se cerró: devuelve el detalle con el cierre. */
  readonly cerrada = output<CajaDetalle>();

  private readonly api = inject(CajasApi);
  private readonly pagosApi = inject(PagosApi);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly autorizacion = inject(AutorizacionFlujo);
  private readonly impresion = inject(ImpresionService);
  private readonly notificacion = inject(NotificacionService);

  protected readonly movimientos = signal<MovimientoCaja[]>([]);
  protected readonly pagos = signal<PagoResumen[]>([]);
  protected readonly columnasMov = ['fecha', 'tipo', 'concepto', 'metodo', 'usuario', 'monto', 'acciones'];
  protected readonly columnasPagos = ['fecha', 'comprobante', 'ticket', 'total', 'estado', 'acciones'];

  protected readonly caja = computed(() => this.detalle().caja);
  protected readonly r = computed(() => this.detalle().resumen);
  protected readonly moneda = computed(() => this.detalle().encabezado.moneda);
  protected readonly abierta = computed(() => this.caja().estado === 'ABIERTA');
  protected readonly propia = computed(() => this.caja().usuarioId === this.auth.usuario()?.id);
  protected readonly puedeMover = computed(() => this.abierta() && this.propia() && this.auth.tienePermiso(P.CAJA_OPERAR));
  protected readonly puedeCerrar = computed(() => this.abierta()
    && (this.propia() ? this.auth.tienePermiso(P.CAJA_OPERAR) : this.auth.tienePermiso(P.CAJA_SUPERVISAR)));
  protected readonly puedeAnularPagos = computed(() => this.abierta()
    && this.auth.tienePermiso(P.PAGO_REGISTRAR, P.PAGO_ANULAR));
  protected readonly egresosTotales = computed(() => this.r().totalEgresos + this.r().totalGastos);

  constructor() {
    effect(() => {
      const id = this.caja().id;
      // se recarga cada vez que cambia el detalle (nuevo resumen = nuevos movimientos)
      this.detalle();
      this.cargarListas(id);
    });
  }

  protected registrarMovimiento(): void {
    this.dialog.open(MovimientoDialogo, { width: '560px' }).afterClosed().subscribe((m?: MovimientoCaja) => {
      if (m) {
        this.notificacion.exito(`${TIPOS_MOVIMIENTO[m.tipo]} registrado`);
        this.cambio.emit();
      }
    });
  }

  protected revertir(m: MovimientoCaja): void {
    this.dialog.open(MotivoDialogo, {
      width: '480px',
      data: {
        titulo: `Revertir ${TIPOS_MOVIMIENTO[m.tipo].toLowerCase()}`,
        mensaje: `Se registrará un movimiento contrario por $${m.monto.toFixed(2)}. Los movimientos nunca se eliminan.`,
        accion: 'Revertir',
        peligro: true,
      },
    }).afterClosed().subscribe((motivo?: string) => {
      if (motivo) {
        this.autorizacion.ejecutar((aut) => this.api.revertir(m.id, motivo, aut), 'Autorizar reverso')
          .subscribe({ next: () => { this.notificacion.exito('Movimiento revertido'); this.cambio.emit(); }, error: () => undefined });
      }
    });
  }

  protected anularPago(p: PagoResumen): void {
    this.dialog.open(MotivoDialogo, {
      width: '480px',
      data: {
        titulo: `Anular pago ${p.numeroComprobante}`,
        mensaje: `Se devolverán $${p.total.toFixed(2)} y se revertirá el ingreso en la caja. El ticket ${p.ticketNumero} `
          + 'seguirá finalizado. Requiere autorización.',
        accion: 'Anular pago',
        peligro: true,
      },
    }).afterClosed().subscribe((motivo?: string) => {
      if (motivo) {
        this.autorizacion.ejecutar((aut) => this.pagosApi.anular(p.id, motivo, aut), 'Autorizar anulación de pago')
          .subscribe({ next: () => { this.notificacion.exito(`Pago ${p.numeroComprobante} anulado`); this.cambio.emit(); }, error: () => undefined });
      }
    });
  }

  protected reimprimirComprobante(p: PagoResumen): void {
    this.pagosApi.comprobante(p.id).subscribe((c) => this.impresion.imprimirComprobante(c));
  }

  protected cerrar(): void {
    const datos: DatosCierre = { detalle: this.detalle(), ajena: !this.propia() };
    this.dialog.open(CierreDialogo, { width: '760px', maxWidth: '96vw', data: datos }).afterClosed()
      .subscribe((d?: CajaDetalle) => {
        if (d) {
          this.notificacion.exito(`Caja ${d.caja.numero} cerrada`);
          this.cerrada.emit(d);
        }
      });
  }

  protected imprimirReporte(): void {
    this.impresion.imprimirCierre(this.detalle(), this.movimientos());
  }

  protected etiqueta(m: MovimientoCaja): string {
    return TIPOS_MOVIMIENTO[m.tipo];
  }

  protected revertible(m: MovimientoCaja): boolean {
    return this.abierta() && !m.revertido && m.tipo !== 'INGRESO_COBRO' && m.tipo !== 'REVERSO'
      && (this.propia() || this.auth.tienePermiso(P.CAJA_SUPERVISAR));
  }

  private cargarListas(cajaId: number): void {
    this.api.movimientos(cajaId).subscribe((m) => this.movimientos.set([...m].reverse()));
    if (this.auth.tienePermiso(P.PAGO_REGISTRAR, P.CAJA_SUPERVISAR, P.PAGO_ANULAR)) {
      this.pagosApi.listar({ cajaId, size: 100 }).subscribe((p) => this.pagos.set(p.contenido));
    }
  }
}
