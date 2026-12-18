import { Component, effect, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { CatalogosApi, TipoVehiculo } from '../../../core/api/catalogos.api';
import { Espacio, EstadoEspacio, ParqueaderosApi } from '../../../core/api/parqueaderos.api';
import { NotificacionService } from '../../../core/ui/notificacion.service';

/** Mapa de espacios individuales del parqueadero y generación masiva. */
@Component({
  selector: 'app-espacios-parqueadero',
  imports: [ReactiveFormsModule, MatCardModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    MatIconModule, MatMenuModule, MatTooltipModule],
  template: `
    <mat-card appearance="outlined">
      <mat-card-content>
        <p class="texto-secundario">
          Los espacios individuales son opcionales: permiten asignar un puesto a cada vehículo.
          Hay {{ espacios().length }} de {{ capacidad() }} definidos.
        </p>
        <form [formGroup]="form" (ngSubmit)="generar()" class="generar">
          <mat-form-field>
            <mat-label>Prefijo</mat-label>
            <input matInput formControlName="prefijo" placeholder="A-" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Cantidad</mat-label>
            <input matInput type="number" formControlName="cantidad" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Desde el número</mat-label>
            <input matInput type="number" formControlName="numeroInicial" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Tipo de vehículo</mat-label>
            <mat-select formControlName="tipoVehiculoId">
              <mat-option [value]="null">Cualquiera</mat-option>
              @for (t of tipos(); track t.id) {
                <mat-option [value]="t.id">{{ t.nombre }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field>
            <mat-label>Nivel</mat-label>
            <input matInput formControlName="nivel" placeholder="PB" />
          </mat-form-field>
          <button mat-flat-button type="submit" [disabled]="generando()"><mat-icon>add</mat-icon>Generar</button>
        </form>

        <div class="mapa">
          @for (e of espacios(); track e.id) {
            <button type="button" class="espacio" [class]="'espacio ' + e.estado.toLowerCase()"
                    [matMenuTriggerFor]="menu" [matMenuTriggerData]="{ espacio: e }"
                    [matTooltip]="(e.tipoVehiculoNombre ?? 'Cualquier vehículo') + (e.nivel ? ' · ' + e.nivel : '')">
              {{ e.codigo }}
            </button>
          } @empty {
            <div class="vacio">No hay espacios individuales definidos</div>
          }
        </div>
        <div class="leyenda">
          <span><i class="libre"></i>Libre</span><span><i class="ocupado"></i>Ocupado</span>
          <span><i class="reservado"></i>Reservado</span><span><i class="inhabilitado"></i>Inhabilitado</span>
        </div>
      </mat-card-content>
    </mat-card>

    <mat-menu #menu="matMenu">
      <ng-template matMenuContent let-espacio="espacio">
        @for (estado of estadosManuales; track estado) {
          <button mat-menu-item [disabled]="espacio.estado === estado || espacio.estado === 'OCUPADO'"
                  (click)="cambiarEstado(espacio, estado)">Marcar {{ estado.toLowerCase() }}</button>
        }
      </ng-template>
    </mat-menu>
  `,
  styles: `
    mat-card { margin-top: 16px; }
    .generar { display: flex; flex-wrap: wrap; gap: 8px 12px; align-items: center; margin: 12px 0; }
    .generar mat-form-field { width: 150px; }
    .mapa { display: grid; grid-template-columns: repeat(auto-fill, minmax(76px, 1fr)); gap: 8px; margin-top: 8px; }
    .espacio {
      border: 1px solid transparent; border-radius: 8px; padding: 12px 4px; cursor: pointer;
      font: var(--mat-sys-label-medium); font-family: ui-monospace, monospace;
    }
    .libre { background: #e3f5e9; color: #146c2e; border-color: #b7e4c7; }
    .ocupado { background: #fde3e3; color: #a4161a; border-color: #f5b5b5; }
    .reservado { background: #fff4d6; color: #7a5300; border-color: #f3d98b; }
    .inhabilitado { background: var(--mat-sys-surface-container-high); color: var(--mat-sys-outline); }
    .leyenda { display: flex; gap: 16px; margin-top: 16px; font: var(--mat-sys-body-small); flex-wrap: wrap; }
    .leyenda i { display: inline-block; width: 12px; height: 12px; border-radius: 3px; margin-right: 6px;
      vertical-align: middle; }
  `,
})
export class EspaciosParqueadero {
  readonly parqueaderoId = input.required<number>();
  readonly capacidad = input.required<number>();

  private readonly api = inject(ParqueaderosApi);
  private readonly catalogos = inject(CatalogosApi);
  private readonly notificacion = inject(NotificacionService);

  protected readonly espacios = signal<Espacio[]>([]);
  protected readonly tipos = signal<TipoVehiculo[]>([]);
  protected readonly generando = signal(false);
  protected readonly estadosManuales: EstadoEspacio[] = ['LIBRE', 'RESERVADO', 'INHABILITADO'];

  protected readonly form = inject(NonNullableFormBuilder).group({
    prefijo: ['', Validators.pattern(/^[A-Z0-9-]{0,10}$/)],
    cantidad: [10, [Validators.required, Validators.min(1), Validators.max(2000)]],
    numeroInicial: [1, Validators.min(1)],
    tipoVehiculoId: [null as number | null],
    nivel: [''],
  });

  constructor() {
    this.catalogos.tiposVehiculo().subscribe((t) => this.tipos.set(t));
    effect(() => this.cargar(this.parqueaderoId()));
  }

  protected generar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.generando.set(true);
    this.api.generarEspacios(this.parqueaderoId(), { ...v, prefijo: v.prefijo.toUpperCase(), nivel: v.nivel || null })
      .subscribe({
        next: (r) => {
          this.generando.set(false);
          this.notificacion.exito(`${r.length} espacios creados`);
          this.cargar(this.parqueaderoId());
        },
        error: () => this.generando.set(false),
      });
  }

  protected cambiarEstado(e: Espacio, estado: EstadoEspacio): void {
    this.api.cambiarEstadoEspacio(this.parqueaderoId(), e.id, estado)
      .subscribe((r) => this.espacios.update((l) => l.map((x) => (x.id === r.id ? r : x))));
  }

  private cargar(id: number): void {
    this.api.espacios(id).subscribe((e) => this.espacios.set(e));
  }
}
