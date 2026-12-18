import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, effect, ElementRef, inject, input, signal, viewChild } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { finalize, Observable } from 'rxjs';
import { CajaDetalle, CajasApi } from '../../core/api/cajas.api';
import { CatalogosApi, MetodoPago } from '../../core/api/catalogos.api';
import { Descuento, DescuentosApi } from '../../core/api/descuentos.api';
import { Comprobante, PagosApi } from '../../core/api/pagos.api';
import { Liquidacion, Ticket, TicketsApi } from '../../core/api/tickets.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { mensajeDeError, problemaDe } from '../../core/http/problema';
import { AutorizacionFlujo } from '../../core/ui/autorizacion.service';
import { centavos, sugerenciasEfectivo } from '../../core/ui/dinero';
import { ImpresionService } from '../../core/ui/impresion.service';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { formatoPermanencia, minutosDesde, RelojService } from '../../core/ui/reloj.service';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../shared/estado-chip/estado-chip';
import { MotivoDialogo } from './motivo-dialogo';

const IMPRIMIR_COMPROBANTE = 'akira.imprimirComprobante';
const ICONOS_METODO: Record<string, string> = {
  EFECTIVO: 'payments', TARJETA: 'credit_card', TRANSFERENCIA: 'account_balance', OTRO: 'more_horiz',
};

@Component({
  selector: 'app-salida',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatButtonModule, MatButtonToggleModule, MatSlideToggleModule, MatIconModule, MatTooltipModule,
    MatProgressBarModule, RouterLink, EncabezadoPagina, EstadoChip],
  templateUrl: './salida.html',
  styleUrl: './salida.scss',
})
export class Salida {
  /** Id de ticket recibido desde la lista de estacionados (?ticket=). */
  readonly ticket = input<string>();

  protected readonly auth = inject(AuthService);
  private readonly api = inject(TicketsApi);
  private readonly descuentosApi = inject(DescuentosApi);
  private readonly cajasApi = inject(CajasApi);
  private readonly pagosApi = inject(PagosApi);
  private readonly catalogosApi = inject(CatalogosApi);
  private readonly autorizacion = inject(AutorizacionFlujo);
  private readonly reloj = inject(RelojService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  protected readonly impresion = inject(ImpresionService);
  private readonly notificacion = inject(NotificacionService);
  private readonly campoBusqueda = viewChild<ElementRef<HTMLInputElement>>('campoBusqueda');
  private readonly campoRecibido = viewChild<ElementRef<HTMLInputElement>>('campoRecibido');

  protected readonly busqueda = new FormControl('', { nonNullable: true });
  protected readonly descuento = new FormControl<number | null>(null);
  protected readonly observaciones = new FormControl('', { nonNullable: true });
  protected readonly recibido = new FormControl<number | null>(null);
  protected readonly referencia = new FormControl('', { nonNullable: true });

  protected readonly actual = signal<Ticket | null>(null);
  protected readonly liquidacion = signal<Liquidacion | null>(null);
  protected readonly descuentos = signal<Descuento[]>([]);
  protected readonly buscando = signal(false);
  protected readonly procesando = signal(false);
  protected readonly errorBusqueda = signal<string | null>(null);

  /** Caja abierta del usuario: undefined mientras carga, null si no tiene. */
  protected readonly caja = signal<CajaDetalle | null | undefined>(undefined);
  protected readonly metodos = signal<MetodoPago[]>([]);
  protected readonly metodoId = signal<number | null>(null);
  protected readonly valorRecibido = signal<number | null>(null);
  protected readonly comprobante = signal<Comprobante | null>(null);
  /** Pago confirmado de un ticket ya finalizado (para reimprimir el comprobante). */
  protected readonly pagoPrevioId = signal<number | null>(null);
  protected readonly imprimirComprobante = signal(localStorage.getItem(IMPRIMIR_COMPROBANTE) !== 'false');
  /** Clave del intento de cobro: un reintento (doble clic, red lenta) no registra dos pagos. */
  private claveCobro = crypto.randomUUID();

  protected readonly ahora = this.reloj.ahora;
  protected readonly minutos = computed(() => {
    const t = this.actual();
    return t ? (t.minutosPermanencia ?? minutosDesde(t.fechaIngreso, this.ahora())) : 0;
  });
  protected readonly permanencia = computed(() => formatoPermanencia(this.minutos()));
  protected readonly activo = computed(() => this.actual()?.estado === 'ACTIVO');
  protected readonly sinCosto = computed(() => this.liquidacion()?.total === 0);

  protected readonly puedeAplicarDescuento = computed(() => this.auth.tienePermiso(P.DESCUENTO_APLICAR));
  protected readonly puedeSalidaEspecial = computed(() => this.auth.tienePermiso(P.TICKET_SALIDA_ESPECIAL));
  protected readonly puedeAnular = computed(() => this.auth.tienePermiso(P.TICKET_ANULAR));
  protected readonly puedeReimprimir = computed(() => this.auth.tienePermiso(P.TICKET_REIMPRIMIR));
  protected readonly puedeCobrar = computed(() => this.auth.tienePermiso(P.PAGO_REGISTRAR));
  protected readonly puedeAbrirCaja = computed(() => this.auth.tienePermiso(P.CAJA_OPERAR));

  protected readonly metodo = computed(() => this.metodos().find((m) => m.id === this.metodoId()) ?? null);
  protected readonly total = computed(() => this.liquidacion()?.total ?? 0);
  protected readonly sugerencias = computed(() => sugerenciasEfectivo(this.total()));
  protected readonly vuelto = computed(() => {
    const r = this.valorRecibido();
    return r == null ? null : centavos(r - this.total());
  });
  protected readonly listoParaCobrar = computed(() => {
    const m = this.metodo();
    if (!m || !this.caja() || this.total() <= 0) {
      return false;
    }
    if (m.permiteVuelto) {
      const v = this.vuelto();
      return v == null || v >= 0;
    }
    return true;
  });
  protected readonly iconoMetodo = (m: MetodoPago) => ICONOS_METODO[m.categoria] ?? 'payments';

  constructor() {
    const destroy = inject(DestroyRef);
    // El valor cambia con el tiempo: se recalcula en el servidor cada 30 s
    const id = setInterval(() => this.recalcular(), 30000);
    destroy.onDestroy(() => clearInterval(id));
    this.descuento.valueChanges.subscribe(() => this.recalcular());

    this.recibido.valueChanges.subscribe((v) => this.valorRecibido.set(v == null || isNaN(v) ? null : v));
    this.catalogosApi.metodosPago().subscribe((m) => {
      this.metodos.set(m);
      this.metodoId.set(m[0]?.id ?? null);
    });

    effect(() => {
      const pid = this.auth.parqueaderoId();
      if (pid != null) {
        this.descuentosApi.listar(pid).subscribe((d) => this.descuentos.set(d.filter((x) => this.vigente(x))));
        this.cargarCaja();
      }
    });
    effect(() => {
      const t = this.ticket();
      if (t) {
        this.cargar(this.api.obtener(Number(t)));
      }
    });
  }

  protected buscar(): void {
    const codigo = this.busqueda.value.trim();
    if (codigo) {
      this.cargar(this.api.buscar(codigo));
    }
  }

  protected limpiar(): void {
    this.actual.set(null);
    this.liquidacion.set(null);
    this.descuento.setValue(null, { emitEvent: false });
    this.observaciones.setValue('');
    this.recibido.setValue(null);
    this.referencia.setValue('');
    this.comprobante.set(null);
    this.pagoPrevioId.set(null);
    this.claveCobro = crypto.randomUUID();
    this.metodoId.set(this.metodos()[0]?.id ?? null);
    this.busqueda.setValue('');
    this.errorBusqueda.set(null);
    if (this.ticket()) {
      this.router.navigate([], { queryParams: {}, replaceUrl: true });
    }
    setTimeout(() => this.campoBusqueda()?.nativeElement.focus());
  }

  protected registrarSalida(): void {
    const t = this.actual();
    if (!t) {
      return;
    }
    this.procesando.set(true);
    this.api.salida(t.id, this.observaciones.value || null).subscribe({
      next: (r) => {
        this.procesando.set(false);
        this.notificacion.exito(`Salida registrada: ${r.placa}`);
        this.limpiar();
      },
      error: () => {
        this.procesando.set(false);
        this.recalcular();
      },
    });
  }

  protected salidaAutorizada(): void {
    const t = this.actual()!;
    const l = this.liquidacion();
    this.dialog.open(MotivoDialogo, {
      width: '480px',
      data: {
        titulo: 'Salida autorizada sin cobro',
        mensaje: `El vehículo ${t.placa} saldrá sin pagar${l ? ' $' + l.subtotal.toFixed(2) : ''}. `
          + 'Este procedimiento especial queda registrado en auditoría con su usuario.',
        accion: 'Autorizar salida',
        peligro: true,
      },
    }).afterClosed().subscribe((motivo?: string) => {
      if (motivo) {
        this.api.salidaAutorizada(t.id, motivo).subscribe(() => {
          this.notificacion.exito(`Salida autorizada: ${t.placa}`);
          this.limpiar();
        });
      }
    });
  }

  protected anular(): void {
    const t = this.actual()!;
    this.dialog.open(MotivoDialogo, {
      width: '480px',
      data: {
        titulo: `Anular ticket ${t.numero}`,
        mensaje: 'Use la anulación solo para tickets emitidos por error.',
        accion: 'Anular ticket',
        peligro: true,
      },
    }).afterClosed().subscribe((motivo?: string) => {
      if (motivo) {
        this.api.anular(t.id, motivo).subscribe(() => {
          this.notificacion.exito(`Ticket ${t.numero} anulado`);
          this.limpiar();
        });
      }
    });
  }

  protected seleccionarMetodo(id: number): void {
    this.metodoId.set(id);
    if (this.metodo()?.permiteVuelto) {
      setTimeout(() => this.campoRecibido()?.nativeElement.focus());
    }
  }

  protected usarMonto(valor: number): void {
    this.recibido.setValue(valor);
  }

  protected cambiarImpresion(valor: boolean): void {
    this.imprimirComprobante.set(valor);
    localStorage.setItem(IMPRIMIR_COMPROBANTE, String(valor));
  }

  /** Registra el pago con una sola forma de pago; el servidor recalcula y valida el total. */
  protected cobrar(): void {
    const t = this.actual();
    const m = this.metodo();
    if (!t || !m || !this.listoParaCobrar() || this.procesando()) {
      return;
    }
    const total = this.total();
    if (m.requiereReferencia && !this.referencia.value.trim()) {
      this.referencia.markAsTouched();
      this.notificacion.error(`Ingrese la referencia de la transacción (${m.nombre})`);
      return;
    }
    const req = {
      ticketId: t.id,
      descuentoId: this.descuento.value,
      idempotencyKey: this.claveCobro,
      observaciones: this.observaciones.value || null,
      detalles: [{
        metodoPagoId: m.id,
        monto: total,
        montoRecibido: m.permiteVuelto ? (this.valorRecibido() ?? total) : null,
        referencia: this.referencia.value.trim() || null,
      }],
    };
    this.procesando.set(true);
    this.autorizacion.ejecutar((aut) => this.pagosApi.registrar(req, aut), 'Autorizar descuento')
      .pipe(finalize(() => this.procesando.set(false)))
      .subscribe({
        next: (c) => {
          this.comprobante.set(c);
          this.actual.set(c.ticket);
          this.claveCobro = crypto.randomUUID();
          this.notificacion.exito(`Cobro registrado: ${c.pago.numeroComprobante}`);
          if (this.imprimirComprobante()) {
            this.impresion.imprimirComprobante(c);
          }
          this.cargarCaja();
        },
        error: (err) => {
          const codigo = problemaDe(err)?.codigo;
          if (codigo === 'MONTO_NO_COINCIDE' || codigo === 'TICKET_NO_ACTIVO') {
            this.recalcular();
          } else if (codigo === 'CAJA_NO_ABIERTA') {
            this.cargarCaja();
          }
        },
      });
  }

  protected reimprimirComprobante(id: number): void {
    this.pagosApi.comprobante(id).subscribe((c) => this.impresion.imprimirComprobante(c));
  }

  protected reimprimir(): void {
    this.api.impresion(this.actual()!.id, true).subscribe((d) =>
      this.impresion.imprimirTicket(d).catch(() => this.notificacion.error('No se pudo imprimir')));
  }

  protected etiquetaDescuento(d: Descuento): string {
    const valor = d.tipo === 'PORCENTAJE' ? `${d.valor} %` : d.tipo === 'MONTO_FIJO' ? `$${d.valor}` : `${d.valor} min`;
    return `${d.nombre} (${valor})${d.requiereAutorizacion ? ' · requiere autorización' : ''}`;
  }

  private cargar(origen: Observable<Ticket>): void {
    this.buscando.set(true);
    this.errorBusqueda.set(null);
    this.descuento.setValue(null, { emitEvent: false });
    origen.subscribe({
      next: (t) => {
        this.buscando.set(false);
        this.actual.set(t);
        this.liquidacion.set(null);
        this.comprobante.set(null);
        this.recibido.setValue(null);
        this.referencia.setValue('');
        this.pagoPrevioId.set(null);
        this.claveCobro = crypto.randomUUID();
        this.busqueda.setValue('');
        this.recalcular();
        if (t.estado !== 'ACTIVO' && (t.valorTotal ?? 0) > 0
          && this.auth.tienePermiso(P.PAGO_REGISTRAR, P.CAJA_SUPERVISAR, P.PAGO_ANULAR)) {
          this.pagosApi.listar({ ticketId: t.id, estado: 'CONFIRMADO', size: 1 })
            .subscribe((p) => this.pagoPrevioId.set(p.contenido[0]?.id ?? null));
        }
      },
      error: (err) => {
        this.buscando.set(false);
        this.actual.set(null);
        this.liquidacion.set(null);
        this.errorBusqueda.set(mensajeDeError(err));
      },
    });
  }

  private recalcular(): void {
    const t = this.actual();
    if (!t) {
      return;
    }
    this.api.liquidar(t.id, this.descuento.value).subscribe({
      next: (l) => {
        this.liquidacion.set(l);
        this.actual.set(l.ticket);
      },
      error: () => this.descuento.setValue(null, { emitEvent: false }),
    });
  }

  private cargarCaja(): void {
    if (!this.auth.tienePermiso(P.PAGO_REGISTRAR, P.CAJA_OPERAR)) {
      this.caja.set(null);
      return;
    }
    this.cajasApi.actual().subscribe({
      next: (c) => this.caja.set(c),
      error: () => this.caja.set(null),
    });
  }

  private vigente(d: Descuento): boolean {
    const ahora = Date.now();
    return d.activo && (!d.vigenteDesde || new Date(d.vigenteDesde).getTime() <= ahora)
      && (!d.vigenteHasta || new Date(d.vigenteHasta).getTime() > ahora);
  }
}
