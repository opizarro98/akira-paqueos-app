import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, effect, ElementRef, inject, input, signal, viewChild } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { Descuento, DescuentosApi } from '../../core/api/descuentos.api';
import { Liquidacion, Ticket, TicketsApi } from '../../core/api/tickets.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { mensajeDeError } from '../../core/http/problema';
import { ImpresionService } from '../../core/ui/impresion.service';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { formatoPermanencia, minutosDesde, RelojService } from '../../core/ui/reloj.service';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../shared/estado-chip/estado-chip';
import { MotivoDialogo } from './motivo-dialogo';

@Component({
  selector: 'app-salida',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatButtonModule, MatIconModule, MatTooltipModule, MatProgressBarModule, EncabezadoPagina,
    EstadoChip],
  templateUrl: './salida.html',
  styleUrl: './salida.scss',
})
export class Salida {
  /** Id de ticket recibido desde la lista de estacionados (?ticket=). */
  readonly ticket = input<string>();

  protected readonly auth = inject(AuthService);
  private readonly api = inject(TicketsApi);
  private readonly descuentosApi = inject(DescuentosApi);
  private readonly reloj = inject(RelojService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly impresion = inject(ImpresionService);
  private readonly notificacion = inject(NotificacionService);
  private readonly campoBusqueda = viewChild<ElementRef<HTMLInputElement>>('campoBusqueda');

  protected readonly busqueda = new FormControl('', { nonNullable: true });
  protected readonly descuento = new FormControl<number | null>(null);
  protected readonly observaciones = new FormControl('', { nonNullable: true });

  protected readonly actual = signal<Ticket | null>(null);
  protected readonly liquidacion = signal<Liquidacion | null>(null);
  protected readonly descuentos = signal<Descuento[]>([]);
  protected readonly buscando = signal(false);
  protected readonly procesando = signal(false);
  protected readonly errorBusqueda = signal<string | null>(null);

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

  constructor() {
    const destroy = inject(DestroyRef);
    // El valor cambia con el tiempo: se recalcula en el servidor cada 30 s
    const id = setInterval(() => this.recalcular(), 30000);
    destroy.onDestroy(() => clearInterval(id));
    this.descuento.valueChanges.subscribe(() => this.recalcular());

    effect(() => {
      const pid = this.auth.parqueaderoId();
      if (pid != null) {
        this.descuentosApi.listar(pid).subscribe((d) => this.descuentos.set(d.filter((x) => this.vigente(x))));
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
        this.busqueda.setValue('');
        this.recalcular();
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

  private vigente(d: Descuento): boolean {
    const ahora = Date.now();
    return d.activo && (!d.vigenteDesde || new Date(d.vigenteDesde).getTime() <= ahora)
      && (!d.vigenteHasta || new Date(d.vigenteHasta).getTime() > ahora);
  }
}
