import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { Parqueadero, ParqueaderosApi } from '../../../core/api/parqueaderos.api';
import { AuthService } from '../../../core/auth/auth.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';

@Component({
  selector: 'app-parqueaderos-lista',
  imports: [RouterLink, MatTableModule, MatButtonModule, MatIconModule, MatProgressBarModule,
    MatTooltipModule, EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Parqueaderos" icono="garage" subtitulo="Establecimientos, capacidad y configuración">
      @if (auth.usuario()?.superAdmin) {
        <a mat-flat-button routerLink="nuevo"><mat-icon>add</mat-icon>Nuevo parqueadero</a>
      }
    </app-encabezado-pagina>

    <div class="tarjeta-tabla">
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <div class="tabla-scroll">
        <table mat-table [dataSource]="parqueaderos()">
          <ng-container matColumnDef="nombre">
            <th mat-header-cell *matHeaderCellDef>Parqueadero</th>
            <td mat-cell *matCellDef="let p">
              <strong>{{ p.nombreComercial }}</strong>
              <div class="texto-secundario">{{ p.codigo }} · {{ p.empresaNombre }}</div>
            </td>
          </ng-container>
          <ng-container matColumnDef="direccion">
            <th mat-header-cell *matHeaderCellDef>Dirección</th>
            <td mat-cell *matCellDef="let p">{{ p.direccion }}</td>
          </ng-container>
          <ng-container matColumnDef="ocupacion">
            <th mat-header-cell *matHeaderCellDef>Ocupación</th>
            <td mat-cell *matCellDef="let p">
              <div class="ocupacion">
                <mat-progress-bar mode="determinate" [value]="p.espaciosOcupados / p.capacidadTotal * 100" />
                <span>{{ p.espaciosOcupados }} / {{ p.capacidadTotal }}</span>
              </div>
            </td>
          </ng-container>
          <ng-container matColumnDef="estado">
            <th mat-header-cell *matHeaderCellDef>Estado</th>
            <td mat-cell *matCellDef="let p"><app-estado-chip [texto]="p.activo ? 'Activo' : 'Inactivo'" [activo]="p.activo" /></td>
          </ng-container>
          <ng-container matColumnDef="acciones">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let p" class="celda-acciones">
              <a mat-icon-button [routerLink]="[p.id]" matTooltip="Ver y editar"><mat-icon>chevron_right</mat-icon></a>
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columnas"></tr>
          <tr mat-row *matRowDef="let row; columns: columnas" class="fila-clic" (click)="abrir(row)"></tr>
          <tr class="mat-row" *matNoDataRow><td class="vacio" [attr.colspan]="columnas.length">No hay parqueaderos</td></tr>
        </table>
      </div>
    </div>
  `,
  styles: `
    .ocupacion { display: flex; align-items: center; gap: 10px; min-width: 160px; }
    .ocupacion mat-progress-bar { flex: 1; }
    .fila-clic { cursor: pointer; }
  `,
})
export class ParqueaderosLista implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ParqueaderosApi);
  private readonly router = inject(Router);
  protected readonly columnas = ['nombre', 'direccion', 'ocupacion', 'estado', 'acciones'];
  protected readonly parqueaderos = signal<Parqueadero[]>([]);
  protected readonly cargando = signal(true);

  ngOnInit(): void {
    this.api.listar().subscribe({
      next: (p) => {
        this.parqueaderos.set(p);
        this.cargando.set(false);
      },
      error: () => this.cargando.set(false),
    });
  }

  protected abrir(p: Parqueadero): void {
    this.router.navigate(['/admin/parqueaderos', p.id]);
  }
}
