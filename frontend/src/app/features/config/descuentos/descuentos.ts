import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Descuento, DescuentosApi } from '../../../core/api/descuentos.api';
import { AuthService } from '../../../core/auth/auth.service';
import { P } from '../../../core/auth/permisos';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';
import { DatosDescuento, DescuentoDialogo } from './descuento-dialogo';

@Component({
  selector: 'app-descuentos',
  imports: [CurrencyPipe, DatePipe, MatTableModule, MatButtonModule, MatIconModule, MatMenuModule,
    MatProgressBarModule, EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Descuentos" icono="percent" subtitulo="Convenios y promociones aplicables al cobro">
      <button mat-flat-button (click)="abrir(null)"><mat-icon>add</mat-icon>Nuevo descuento</button>
    </app-encabezado-pagina>
    <div class="tarjeta-tabla">
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <div class="tabla-scroll">
        <table mat-table [dataSource]="descuentos()">
          <ng-container matColumnDef="codigo">
            <th mat-header-cell *matHeaderCellDef>Código</th>
            <td mat-cell *matCellDef="let d" class="monoespaciado">{{ d.codigo }}</td>
          </ng-container>
          <ng-container matColumnDef="nombre">
            <th mat-header-cell *matHeaderCellDef>Nombre</th>
            <td mat-cell *matCellDef="let d">
              {{ d.nombre }}
              @if (d.requiereAutorizacion) { <mat-icon inline title="Requiere autorización">verified_user</mat-icon> }
            </td>
          </ng-container>
          <ng-container matColumnDef="valor">
            <th mat-header-cell *matHeaderCellDef>Valor</th>
            <td mat-cell *matCellDef="let d">
              @switch (d.tipo) {
                @case ('PORCENTAJE') { {{ d.valor }} % }
                @case ('MONTO_FIJO') { {{ d.valor | currency: 'USD' }} }
                @default { {{ d.valor }} min gratis }
              }
            </td>
          </ng-container>
          <ng-container matColumnDef="ambito">
            <th mat-header-cell *matHeaderCellDef>Aplica a</th>
            <td mat-cell *matCellDef="let d">
              <app-estado-chip [texto]="d.parqueaderoId ? 'Este parqueadero' : 'Global'" [tono]="d.parqueaderoId ? 'neutro' : 'info'" />
            </td>
          </ng-container>
          <ng-container matColumnDef="vigencia">
            <th mat-header-cell *matHeaderCellDef>Vigencia</th>
            <td mat-cell *matCellDef="let d" class="texto-secundario">
              @if (d.vigenteDesde || d.vigenteHasta) {
                {{ d.vigenteDesde ? (d.vigenteDesde | date: 'shortDate') : '…' }} – {{ d.vigenteHasta ? (d.vigenteHasta | date: 'shortDate') : '…' }}
              } @else { Permanente }
            </td>
          </ng-container>
          <ng-container matColumnDef="estado">
            <th mat-header-cell *matHeaderCellDef>Estado</th>
            <td mat-cell *matCellDef="let d"><app-estado-chip [texto]="d.activo ? 'Activo' : 'Inactivo'" [activo]="d.activo" /></td>
          </ng-container>
          <ng-container matColumnDef="acciones">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let d" class="celda-acciones">
              @if (editable(d)) {
                <button mat-icon-button [matMenuTriggerFor]="menu" aria-label="Acciones"><mat-icon>more_vert</mat-icon></button>
                <mat-menu #menu="matMenu">
                  <button mat-menu-item (click)="abrir(d)"><mat-icon>edit</mat-icon>Editar</button>
                  <button mat-menu-item (click)="cambiarEstado(d)">
                    <mat-icon>{{ d.activo ? 'block' : 'check_circle' }}</mat-icon>{{ d.activo ? 'Desactivar' : 'Activar' }}
                  </button>
                </mat-menu>
              }
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columnas"></tr>
          <tr mat-row *matRowDef="let row; columns: columnas"></tr>
          <tr class="mat-row" *matNoDataRow><td class="vacio" [attr.colspan]="columnas.length">No hay descuentos</td></tr>
        </table>
      </div>
    </div>
  `,
})
export class Descuentos {
  private readonly api = inject(DescuentosApi);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly notificacion = inject(NotificacionService);

  protected readonly columnas = ['codigo', 'nombre', 'valor', 'ambito', 'vigencia', 'estado', 'acciones'];
  protected readonly descuentos = signal<Descuento[]>([]);
  protected readonly cargando = signal(false);
  /** Los descuentos globales solo los gestiona quien tiene el permiso a nivel global. */
  private readonly gestionaGlobales = computed(() =>
    this.auth.usuario()?.permisosGlobales.includes(P.DESCUENTO_GESTIONAR) ?? false);

  constructor() {
    effect(() => {
      const id = this.auth.parqueaderoId();
      if (id != null) {
        this.cargar(id);
      }
    });
  }

  protected editable(d: Descuento): boolean {
    return d.parqueaderoId != null || this.gestionaGlobales();
  }

  protected abrir(d: Descuento | null): void {
    const datos: DatosDescuento = {
      descuento: d,
      parqueaderoId: this.auth.parqueaderoId(),
      parqueaderoNombre: this.auth.parqueaderoActual()?.nombre ?? 'Este parqueadero',
      permiteGlobal: this.gestionaGlobales(),
    };
    this.dialog.open(DescuentoDialogo, { data: datos, width: '640px' }).afterClosed().subscribe((r) => {
      if (r) {
        this.notificacion.exito('Descuento guardado');
        this.cargar(this.auth.parqueaderoId()!);
      }
    });
  }

  protected cambiarEstado(d: Descuento): void {
    this.api.cambiarEstado(d.id, !d.activo).subscribe((r) =>
      this.descuentos.update((l) => l.map((x) => (x.id === r.id ? r : x))));
  }

  private cargar(parqueaderoId: number): void {
    this.cargando.set(true);
    this.api.listar(parqueaderoId).subscribe({
      next: (d) => {
        this.descuentos.set(d);
        this.cargando.set(false);
      },
      error: () => this.cargando.set(false),
    });
  }
}
