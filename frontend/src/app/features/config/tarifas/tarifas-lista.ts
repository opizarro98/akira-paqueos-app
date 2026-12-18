import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { TarifaResumen, TarifasApi } from '../../../core/api/tarifas.api';
import { AuthService } from '../../../core/auth/auth.service';
import { P } from '../../../core/auth/permisos';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';

@Component({
  selector: 'app-tarifas-lista',
  imports: [DatePipe, RouterLink, MatTableModule, MatButtonModule, MatIconModule, MatProgressBarModule,
    EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Tarifas" icono="sell"
                           [subtitulo]="'Tarifas de ' + (auth.parqueaderoActual()?.nombre ?? '')">
      @if (puedeGestionar()) {
        <a mat-flat-button routerLink="nueva"><mat-icon>add</mat-icon>Nueva tarifa</a>
      }
    </app-encabezado-pagina>
    <div class="tarjeta-tabla">
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <div class="tabla-scroll">
        <table mat-table [dataSource]="tarifas()">
          <ng-container matColumnDef="tipo">
            <th mat-header-cell *matHeaderCellDef>Tipo de vehículo</th>
            <td mat-cell *matCellDef="let t">{{ t.tipoVehiculoNombre }}</td>
          </ng-container>
          <ng-container matColumnDef="nombre">
            <th mat-header-cell *matHeaderCellDef>Tarifa</th>
            <td mat-cell *matCellDef="let t"><strong>{{ t.nombre }}</strong></td>
          </ng-container>
          <ng-container matColumnDef="vigencia">
            <th mat-header-cell *matHeaderCellDef>Vigencia</th>
            <td mat-cell *matCellDef="let t">
              {{ t.vigenteDesde | date: 'short' }} → {{ t.vigenteHasta ? (t.vigenteHasta | date: 'short') : 'sin fin' }}
            </td>
          </ng-container>
          <ng-container matColumnDef="estado">
            <th mat-header-cell *matHeaderCellDef>Estado</th>
            <td mat-cell *matCellDef="let t">
              @if (!t.activo) {
                <app-estado-chip texto="Inactiva" />
              } @else if (t.vigente) {
                <app-estado-chip texto="Vigente" tono="exito" />
              } @else {
                <app-estado-chip [texto]="esFutura(t) ? 'Programada' : 'Vencida'" [tono]="esFutura(t) ? 'info' : 'neutro'" />
              }
            </td>
          </ng-container>
          <ng-container matColumnDef="acciones">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let t" class="celda-acciones"><mat-icon>chevron_right</mat-icon></td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columnas"></tr>
          <tr mat-row *matRowDef="let row; columns: columnas" class="fila-clic" [class.apagada]="!row.vigente"
              (click)="abrir(row)"></tr>
          <tr class="mat-row" *matNoDataRow>
            <td class="vacio" [attr.colspan]="columnas.length">No hay tarifas: sin tarifa vigente no se pueden registrar ingresos.</td>
          </tr>
        </table>
      </div>
    </div>
  `,
  styles: `.fila-clic { cursor: pointer; } .apagada { opacity: 0.65; }`,
})
export class TarifasLista {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(TarifasApi);
  private readonly router = inject(Router);
  protected readonly columnas = ['tipo', 'nombre', 'vigencia', 'estado', 'acciones'];
  protected readonly tarifas = signal<TarifaResumen[]>([]);
  protected readonly cargando = signal(false);
  protected readonly puedeGestionar = computed(() => this.auth.tienePermiso(P.TARIFA_GESTIONAR));

  constructor() {
    effect(() => {
      const id = this.auth.parqueaderoId();
      if (id != null) {
        this.cargando.set(true);
        this.api.listar(id).subscribe({
          next: (t) => {
            this.tarifas.set(t);
            this.cargando.set(false);
          },
          error: () => this.cargando.set(false),
        });
      }
    });
  }

  protected esFutura(t: TarifaResumen): boolean {
    return new Date(t.vigenteDesde) > new Date();
  }

  protected abrir(t: TarifaResumen): void {
    this.router.navigate(['/config/tarifas', t.id]);
  }
}
