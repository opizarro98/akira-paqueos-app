import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormArray, FormControl, FormGroup, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { CatalogosApi, TipoVehiculo } from '../../../core/api/catalogos.api';
import { DetalleTarifa, Redondeo, Tarifa, TarifasApi, TipoRegla } from '../../../core/api/tarifas.api';
import { AuthService } from '../../../core/auth/auth.service';
import { P } from '../../../core/auth/permisos';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';

type FilaDetalle = FormGroup<{
  tipoRegla: FormControl<TipoRegla>;
  minutosDesde: FormControl<number>;
  minutosHasta: FormControl<number | null>;
  unidadMinutos: FormControl<number>;
  valorUnidad: FormControl<number>;
  redondeo: FormControl<Redondeo>;
  horaInicio: FormControl<string>;
  horaFin: FormControl<string>;
  descripcion: FormControl<string>;
}>;

/** Plantillas de reglas frecuentes para configurar rápido una tarifa. */
const PLANTILLAS: Record<string, Partial<DetalleTarifa>[]> = {
  hora: [{ tipoRegla: 'TRAMO', minutosDesde: 0, minutosHasta: null, unidadMinutos: 60, valorUnidad: 1, redondeo: 'ARRIBA' }],
  mediaHora: [{ tipoRegla: 'TRAMO', minutosDesde: 0, minutosHasta: null, unidadMinutos: 30, valorUnidad: 0.5, redondeo: 'ARRIBA' }],
  fraccion: [
    { tipoRegla: 'TRAMO', minutosDesde: 0, minutosHasta: 60, unidadMinutos: 60, valorUnidad: 1, redondeo: 'ARRIBA' },
    { tipoRegla: 'TRAMO', minutosDesde: 60, minutosHasta: null, unidadMinutos: 15, valorUnidad: 0.25, redondeo: 'ARRIBA' },
  ],
};

@Component({
  selector: 'app-tarifa-form',
  imports: [CurrencyPipe, ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatButtonModule, MatIconModule, MatTooltipModule, EncabezadoPagina, EstadoChip],
  templateUrl: './tarifa-form.html',
  styles: `
    mat-card { margin-bottom: 16px; }
    .regla { border: 1px solid var(--mat-sys-outline-variant); border-radius: 12px; padding: 12px 12px 4px;
      margin-bottom: 12px; }
    .regla-encabezado { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
    .regla .grilla-form { grid-template-columns: repeat(auto-fill, minmax(150px, 1fr)); }
    .plantillas { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 16px; align-items: center; }
    .simulador { display: flex; flex-wrap: wrap; gap: 16px; }
    .simulador div { padding: 12px 16px; border-radius: 10px; background: var(--mat-sys-surface-container); }
    .simulador strong { display: block; font-size: 18px; }
    .aviso { display: flex; gap: 8px; align-items: center; padding: 12px; border-radius: 10px;
      background: #fff4d6; color: #7a5300; margin-bottom: 16px; }
  `,
})
export class TarifaForm implements OnInit {
  readonly id = input<string>();

  private readonly api = inject(TarifasApi);
  private readonly catalogos = inject(CatalogosApi);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly notificacion = inject(NotificacionService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly tarifa = signal<Tarifa | null>(null);
  protected readonly tipos = signal<TipoVehiculo[]>([]);
  protected readonly guardando = signal(false);
  protected readonly puedeGestionar = this.auth.tienePermiso(P.TARIFA_GESTIONAR);
  /** Tarifa ya aplicada a tickets: sus reglas quedan congeladas. */
  protected readonly bloqueada = computed(() => this.tarifa()?.enUso ?? false);
  protected readonly tiposRegla: TipoRegla[] = ['TRAMO', 'DIARIA', 'NOCTURNA', 'ESPECIAL'];

  protected readonly form = this.fb.group({
    tipoVehiculoId: [0, Validators.min(1)],
    nombre: ['', [Validators.required, Validators.maxLength(100)]],
    descripcion: [''],
    toleranciaMinutos: [5, [Validators.required, Validators.min(0), Validators.max(1440)]],
    valorMinimo: [0, [Validators.required, Validators.min(0)]],
    topeDiario: [null as number | null, Validators.min(0.01)],
    vigenteDesde: [''],
    vigenteHasta: [''],
  });
  protected readonly detalles = new FormArray<FilaDetalle>([]);

  ngOnInit(): void {
    this.catalogos.tiposVehiculo().subscribe((t) => this.tipos.set(t));
    const id = Number(this.id());
    if (id) {
      this.api.obtener(id).subscribe((t) => this.aplicar(t));
    } else {
      this.usarPlantilla('hora');
    }
    if (!this.puedeGestionar) {
      this.form.disable();
      this.detalles.disable();
    }
  }

  protected usarPlantilla(nombre: string): void {
    this.detalles.clear();
    PLANTILLAS[nombre].forEach((d) => this.detalles.push(this.fila(d)));
  }

  protected agregarRegla(): void {
    const ultimo = this.detalles.controls.at(-1)?.getRawValue();
    const desde = ultimo?.tipoRegla === 'TRAMO' && ultimo.minutosHasta ? ultimo.minutosHasta : 0;
    this.detalles.push(this.fila({ tipoRegla: 'TRAMO', minutosDesde: desde, unidadMinutos: 60, valorUnidad: 1 }));
  }

  protected quitarRegla(i: number): void {
    this.detalles.removeAt(i);
  }

  /**
   * Vista previa aproximada (solo tramos, tolerancia, mínimo y tope).
   * El cálculo definitivo lo hace siempre el backend.
   */
  protected readonly ejemplos = [30, 60, 150, 300, 1440];
  protected estimar(minutos: number): number | null {
    const v = this.form.getRawValue();
    if (minutos <= v.toleranciaMinutos) {
      return 0;
    }
    const tramos = this.detalles.getRawValue().filter((d) => d.tipoRegla === 'TRAMO')
      .sort((a, b) => a.minutosDesde - b.minutosDesde);
    if (tramos.length === 0) {
      return null;
    }
    let total = 0;
    for (const [i, t] of tramos.entries()) {
      // Igual que el servidor: los minutos que exceden el último tramo usan su misma regla
      const fin = i === tramos.length - 1 ? Infinity : (t.minutosHasta ?? Infinity);
      const dentro = Math.max(0, Math.min(minutos, fin) - t.minutosDesde);
      if (dentro <= 0) {
        continue;
      }
      const unidades = t.redondeo === 'ARRIBA' ? Math.ceil(dentro / t.unidadMinutos)
        : t.redondeo === 'ABAJO' ? Math.floor(dentro / t.unidadMinutos) : dentro / t.unidadMinutos;
      total += unidades * Number(t.valorUnidad);
    }
    total = Math.max(total, Number(v.valorMinimo));
    if (v.topeDiario) {
      const dias = Math.ceil(minutos / 1440);
      total = Math.min(total, dias * Number(v.topeDiario));
    }
    return Math.round(total * 100) / 100;
  }

  protected etiquetaMinutos(m: number): string {
    return m < 60 ? `${m} min` : m % 60 === 0 ? `${m / 60} h` : `${Math.floor(m / 60)} h ${m % 60} min`;
  }

  protected guardar(): void {
    if (this.form.invalid || this.detalles.invalid) {
      this.form.markAllAsTouched();
      this.detalles.markAllAsTouched();
      return;
    }
    const parqueaderoId = this.tarifa()?.parqueaderoId ?? this.auth.parqueaderoId();
    if (parqueaderoId == null) {
      this.notificacion.error('Seleccione un parqueadero');
      return;
    }
    const v = this.form.getRawValue();
    const req = {
      parqueaderoId,
      tipoVehiculoId: v.tipoVehiculoId,
      nombre: v.nombre,
      descripcion: v.descripcion || null,
      toleranciaMinutos: v.toleranciaMinutos,
      valorMinimo: v.valorMinimo,
      topeDiario: v.topeDiario || null,
      // Solo si se cambió: el input pierde los segundos y el backend conserva el valor original con null
      vigenteDesde: v.vigenteDesde && this.form.controls.vigenteDesde.dirty ? new Date(v.vigenteDesde).toISOString() : null,
      vigenteHasta: v.vigenteHasta ? new Date(v.vigenteHasta).toISOString() : null,
      detalles: this.detalles.getRawValue().map((d, i) => ({
        ...d, orden: i, horaInicio: d.horaInicio || null, horaFin: d.horaFin || null, diasSemana: null,
        descripcion: d.descripcion || null,
      })),
    };
    this.guardando.set(true);
    const t = this.tarifa();
    (t ? this.api.actualizar(t.id, req) : this.api.crear(req)).subscribe({
      next: (r) => {
        this.guardando.set(false);
        this.notificacion.exito(t ? 'Tarifa actualizada' : 'Tarifa creada');
        if (t) {
          this.aplicar(r);
        } else {
          this.router.navigate(['/config/tarifas', r.id]);
        }
      },
      error: () => this.guardando.set(false),
    });
  }

  protected nuevaVersion(): void {
    const t = this.tarifa();
    if (!t) {
      return;
    }
    // Copia las reglas a una tarifa nueva que reemplazará a esta desde ahora
    this.tarifa.set(null);
    this.form.enable();
    this.detalles.enable();
    this.form.patchValue({ nombre: `${t.nombre} (nueva)`, vigenteDesde: '', vigenteHasta: '' });
    this.form.controls.tipoVehiculoId.disable();
    this.notificacion.info('Ajuste las reglas y guarde: la nueva tarifa reemplazará a la actual');
  }

  protected cambiarEstado(): void {
    const t = this.tarifa()!;
    this.confirmacion.confirmar({
      titulo: t.activo ? 'Desactivar tarifa' : 'Activar tarifa',
      mensaje: t.activo ? 'Sin tarifa activa no se podrán registrar ingresos de este tipo de vehículo.' : '¿Activar la tarifa?',
      peligro: t.activo,
    }).subscribe((ok) => ok && this.api.cambiarEstado(t.id, !t.activo).subscribe((r) => this.aplicar(r)));
  }

  private aplicar(t: Tarifa): void {
    this.tarifa.set(t);
    this.form.patchValue({
      tipoVehiculoId: t.tipoVehiculoId, nombre: t.nombre, descripcion: t.descripcion ?? '',
      toleranciaMinutos: t.toleranciaMinutos, valorMinimo: t.valorMinimo, topeDiario: t.topeDiario,
      vigenteDesde: aLocal(t.vigenteDesde), vigenteHasta: t.vigenteHasta ? aLocal(t.vigenteHasta) : '',
    });
    this.form.controls.tipoVehiculoId.disable();
    this.form.markAsPristine();
    this.detalles.clear();
    t.detalles.forEach((d) => this.detalles.push(this.fila(d)));
    if (t.enUso) {
      // Solo nombre, descripción y fin de vigencia
      ['toleranciaMinutos', 'valorMinimo', 'topeDiario', 'vigenteDesde'].forEach((c) => this.form.get(c)?.disable());
      this.detalles.disable();
    }
  }

  private fila(d: Partial<DetalleTarifa>): FilaDetalle {
    return this.fb.group({
      tipoRegla: this.fb.control<TipoRegla>(d.tipoRegla ?? 'TRAMO'),
      minutosDesde: this.fb.control(d.minutosDesde ?? 0, [Validators.required, Validators.min(0)]),
      minutosHasta: this.fb.control<number | null>(d.minutosHasta ?? null, Validators.min(1)),
      unidadMinutos: this.fb.control(d.unidadMinutos ?? 60, [Validators.required, Validators.min(1)]),
      valorUnidad: this.fb.control(Number(d.valorUnidad ?? 0), [Validators.required, Validators.min(0)]),
      redondeo: this.fb.control<Redondeo>(d.redondeo ?? 'ARRIBA'),
      horaInicio: this.fb.control(d.horaInicio?.slice(0, 5) ?? ''),
      horaFin: this.fb.control(d.horaFin?.slice(0, 5) ?? ''),
      descripcion: this.fb.control(d.descripcion ?? ''),
    }) as FilaDetalle;
  }
}

/** ISO -> valor para <input type="datetime-local"> en hora local. */
function aLocal(iso: string): string {
  const d = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
