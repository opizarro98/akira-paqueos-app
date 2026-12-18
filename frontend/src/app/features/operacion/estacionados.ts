import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, DestroyRef, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSortModule, Sort } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router } from '@angular/router';
import { debounceTime, distinctUntilChanged } from 'rxjs';
import { EstadoTicket, TicketResumen, TicketsApi } from '../../core/api/tickets.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { ImpresionService } from '../../core/ui/impresion.service';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { formatoPermanencia, minutosDesde, RelojService, tonoPermanencia } from '../../core/ui/reloj.service';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip, TonoEstado } from '../../shared/estado-chip/estado-chip';
import { MotivoDialogo } from './motivo-dialogo';

const TONO_ESTADO: Record<EstadoTicket, TonoEstado> = {
  ACTIVO: 'info', PAGADO: 'alerta', FINALIZADO: 'exito', ANULADO: 'peligro',
};

@Component({
  selector: 'app-estacionados',
  imports: [DatePipe, CurrencyPipe, ReactiveFormsModule, MatTableModule, MatSortModule, MatPaginatorModule,
    MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule, MatIconModule, MatMenuModule,
    MatTooltipModule, MatProgressBarModule, EncabezadoPagina, EstadoChip],
  templateUrl: './estacionados.html',
  styles: `
    .barra-filtros mat-form-field { min-width: 180px; }
    .busqueda { flex: 1 1 260px; }
    .placa { font: 700 15px/1 monospace; letter-spacing: 1px; }
    .tiempo { display: flex; align-items: center; gap: 8px; }
    .barra-tiempo { width: 6px; height: 28px; border-radius: 3px; }
    .exito { background: #2e9e57; } .info { background: #3b82f6; } .alerta { background: #e0a100; } .peligro { background: #d32f2f; }
    .resumen { display: flex; gap: 24px; flex-wrap: wrap; margin-bottom: 12px; }
    .resumen strong { font-size: 20px; }
    tr.mat-mdc-row:hover { background: var(--mat-sys-surface-container-low); }
  `,
})
export class Estacionados {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(TicketsApi);
  private readonly reloj = inject(RelojService);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly impresion = inject(ImpresionService);
  private readonly notificacion = inject(NotificacionService);

  protected readonly columnas = ['numero', 'placa', 'tipo', 'fechaIngreso', 'tiempo', 'tarifa', 'estado', 'acciones'];
  protected readonly tickets = signal<TicketResumen[]>([]);
  protected readonly total = signal(0);
  protected readonly cargando = signal(false);
  protected readonly pagina = signal(0);
  protected readonly tamano = signal(20);
  protected readonly orden = signal<Sort>({ active: 'fechaIngreso', direction: 'desc' });

  protected readonly busqueda = new FormControl('', { nonNullable: true });
  protected readonly estado = new FormControl<EstadoTicket | 'TODOS'>('ACTIVO', { nonNullable: true });
  protected readonly desde = new FormControl('', { nonNullable: true });
  protected readonly hasta = new FormControl('', { nonNullable: true });

  protected readonly puedeSalida = computed(() => this.auth.tienePermiso(P.TICKET_SALIDA));
  protected readonly puedeAnular = computed(() => this.auth.tienePermiso(P.TICKET_ANULAR));
  protected readonly puedeReimprimir = computed(() => this.auth.tienePermiso(P.TICKET_REIMPRIMIR));
  protected readonly soloActivos = signal(true);

  constructor() {
    const destroy = inject(DestroyRef);
    this.busqueda.valueChanges.pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed(destroy))
      .subscribe(() => this.irAPrimera());
    for (const c of [this.estado, this.desde, this.hasta]) {
      c.valueChanges.pipe(takeUntilDestroyed(destroy)).subscribe(() => this.irAPrimera());
    }
    effect(() => {
      if (this.auth.parqueaderoId() != null) {
        this.cargar();
      }
    });
    // Refresco periódico: refleja ingresos y salidas registrados desde otros puestos
    const id = setInterval(() => this.cargar(true), 30000);
    destroy.onDestroy(() => clearInterval(id));
  }

  protected minutos(t: TicketResumen): number {
    return t.minutosPermanencia ?? minutosDesde(t.fechaIngreso, this.reloj.ahora());
  }

  protected permanencia(t: TicketResumen): string {
    return formatoPermanencia(this.minutos(t));
  }

  protected tono(t: TicketResumen): string {
    return tonoPermanencia(this.minutos(t));
  }

  protected tonoEstado(e: EstadoTicket): TonoEstado {
    return TONO_ESTADO[e];
  }

  protected ordenar(s: Sort): void {
    this.orden.set(s);
    this.irAPrimera();
  }

  protected paginar(e: PageEvent): void {
    this.pagina.set(e.pageIndex);
    this.tamano.set(e.pageSize);
    this.cargar();
  }

  protected abrirSalida(t: TicketResumen): void {
    this.router.navigate(['/operacion/salida'], { queryParams: { ticket: t.id } });
  }

  protected reimprimir(t: TicketResumen): void {
    this.api.impresion(t.id, true).subscribe((d) =>
      this.impresion.imprimirTicket(d).catch(() => this.notificacion.error('No se pudo imprimir')));
  }

  protected anular(t: TicketResumen): void {
    this.dialog.open(MotivoDialogo, {
      width: '480px',
      data: { titulo: `Anular ticket ${t.numero}`, mensaje: `La placa ${t.placa} quedará fuera del parqueadero sin cobro.`,
        accion: 'Anular ticket', peligro: true },
    }).afterClosed().subscribe((motivo?: string) => {
      if (motivo) {
        this.api.anular(t.id, motivo).subscribe(() => {
          this.notificacion.exito(`Ticket ${t.numero} anulado`);
          this.cargar();
        });
      }
    });
  }

  private irAPrimera(): void {
    this.pagina.set(0);
    this.cargar();
  }

  private cargar(silencioso = false): void {
    const estado = this.estado.value;
    this.soloActivos.set(estado === 'ACTIVO');
    const o = this.orden();
    if (!silencioso) {
      this.cargando.set(true);
    }
    this.api.listar({
      estado: estado === 'TODOS' ? undefined : [estado],
      q: this.busqueda.value.trim(),
      desde: this.desde.value ? new Date(`${this.desde.value}T00:00:00`).toISOString() : undefined,
      hasta: this.hasta.value ? new Date(`${this.hasta.value}T23:59:59.999`).toISOString() : undefined,
      page: this.pagina(),
      size: this.tamano(),
      sort: o.direction ? `${o.active},${o.direction}` : undefined,
    }).subscribe({
      next: (p) => {
        this.tickets.set(p.contenido);
        this.total.set(p.totalElementos);
        this.cargando.set(false);
      },
      error: () => this.cargando.set(false),
    });
  }
}
