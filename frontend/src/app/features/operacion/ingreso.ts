import { DatePipe } from '@angular/common';
import { Component, computed, effect, ElementRef, inject, signal, viewChild } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CatalogosApi, TipoVehiculo } from '../../core/api/catalogos.api';
import { Espacio, ParqueaderosApi } from '../../core/api/parqueaderos.api';
import { TarifasApi } from '../../core/api/tarifas.api';
import { ImpresionTicket, Ocupacion, TicketResumen, TicketsApi } from '../../core/api/tickets.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { aplicarErroresServidor } from '../../core/http/problema';
import { ImpresionService } from '../../core/ui/impresion.service';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { formatoPermanencia, minutosDesde, RelojService } from '../../core/ui/reloj.service';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';

const AUTO_IMPRIMIR = 'akira.autoImprimir';

@Component({
  selector: 'app-ingreso',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule,
    MatButtonModule, MatButtonToggleModule, MatSelectModule, MatIconModule, MatSlideToggleModule, MatTooltipModule,
    MatProgressBarModule, EncabezadoPagina],
  templateUrl: './ingreso.html',
  styleUrl: './ingreso.scss',
})
export class Ingreso {
  protected readonly auth = inject(AuthService);
  private readonly tickets = inject(TicketsApi);
  private readonly catalogos = inject(CatalogosApi);
  private readonly tarifas = inject(TarifasApi);
  private readonly parqueaderos = inject(ParqueaderosApi);
  private readonly impresion = inject(ImpresionService);
  private readonly notificacion = inject(NotificacionService);
  private readonly reloj = inject(RelojService);

  private readonly campoPlaca = viewChild<ElementRef<HTMLInputElement>>('campoPlaca');

  protected readonly tipos = signal<TipoVehiculo[]>([]);
  protected readonly tiposConTarifa = signal<Set<number>>(new Set());
  protected readonly espacios = signal<Espacio[]>([]);
  protected readonly ocupacion = signal<Ocupacion | null>(null);
  protected readonly recientes = signal<TicketResumen[]>([]);
  protected readonly ultimo = signal<ImpresionTicket | null>(null);
  protected readonly guardando = signal(false);
  protected readonly autoImprimir = signal(localStorage.getItem(AUTO_IMPRIMIR) !== 'false');
  protected readonly puedeVer = computed(() => this.auth.tienePermiso(P.TICKET_VER));

  protected readonly form = inject(NonNullableFormBuilder).group({
    placa: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9\- ]{3,15}$/)]],
    tipoVehiculoId: [0, Validators.min(1)],
    espacioId: [null as number | null],
    observaciones: ['', Validators.maxLength(500)],
  });

  private readonly tipoSeleccionado = signal(0);
  protected readonly espaciosLibres = computed(() => {
    const tipo = this.tipoSeleccionado();
    return this.espacios().filter((e) => e.activo && e.estado === 'LIBRE'
      && (e.tipoVehiculoId == null || e.tipoVehiculoId === tipo));
  });
  protected readonly lleno = computed(() => this.ocupacion()?.disponibles === 0);

  constructor() {
    this.form.controls.tipoVehiculoId.valueChanges.subscribe((t) => {
      this.tipoSeleccionado.set(t);
      this.form.controls.espacioId.setValue(null);
    });
    effect(() => {
      const id = this.auth.parqueaderoId();
      if (id != null) {
        this.cargar(id);
      }
    });
  }

  protected permanencia(iso: string): string {
    return formatoPermanencia(minutosDesde(iso, this.reloj.ahora()));
  }

  protected cambiarAutoImprimir(valor: boolean): void {
    this.autoImprimir.set(valor);
    localStorage.setItem(AUTO_IMPRIMIR, String(valor));
  }

  protected ingresar(): void {
    if (this.form.invalid || this.guardando()) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.guardando.set(true);
    this.tickets.ingresar({
      placa: v.placa, tipoVehiculoId: v.tipoVehiculoId, espacioId: v.espacioId,
      observaciones: v.observaciones || null,
    }).subscribe({
      next: (r) => {
        this.guardando.set(false);
        this.ultimo.set(r);
        this.notificacion.exito(`Ingreso registrado: ${r.ticket.numero} · ${r.ticket.placa}`);
        if (this.autoImprimir()) {
          this.imprimir(r);
        }
        // Conserva el tipo de vehículo: los ingresos suelen repetirse
        this.form.reset({ placa: '', tipoVehiculoId: v.tipoVehiculoId, espacioId: null, observaciones: '' });
        this.campoPlaca()?.nativeElement.focus();
        this.cargar(this.auth.parqueaderoId()!);
      },
      error: (err) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.form, err);
      },
    });
  }

  protected imprimir(datos: ImpresionTicket): void {
    this.impresion.imprimirTicket(datos).catch(() => this.notificacion.error('No se pudo imprimir el ticket'));
  }

  protected reimprimir(t: TicketResumen): void {
    this.tickets.impresion(t.id, true).subscribe((d) => this.imprimir(d));
  }

  protected readonly puedeReimprimir = computed(() => this.auth.tienePermiso(P.TICKET_REIMPRIMIR));

  private cargar(parqueaderoId: number): void {
    forkJoin({
      tipos: this.catalogos.tiposVehiculo(),
      tarifas: this.tarifas.listar(parqueaderoId),
      espacios: this.parqueaderos.espacios(parqueaderoId),
      ocupacion: this.tickets.ocupacion(),
    }).subscribe(({ tipos, tarifas, espacios, ocupacion }) => {
      this.tipos.set(tipos);
      this.tiposConTarifa.set(new Set(tarifas.filter((t) => t.vigente).map((t) => t.tipoVehiculoId)));
      this.espacios.set(espacios);
      this.ocupacion.set(ocupacion);
      if (!this.form.controls.tipoVehiculoId.value) {
        const preferido = tipos.find((t) => this.tiposConTarifa().has(t.id));
        if (preferido) {
          this.form.controls.tipoVehiculoId.setValue(preferido.id);
        }
      }
    });
    if (this.puedeVer()) {
      this.tickets.listar({ estado: ['ACTIVO'], size: 8, sort: 'fechaIngreso,desc' })
        .subscribe((p) => this.recientes.set(p.contenido));
    }
  }
}
