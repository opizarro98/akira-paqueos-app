import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { CatalogosApi, MetodoPago, TipoVehiculo } from '../../../core/api/catalogos.api';
import { AuthService } from '../../../core/auth/auth.service';
import { P } from '../../../core/auth/permisos';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';
import { MetodoPagoDialogo, TipoVehiculoDialogo } from './catalogo-dialogos';

@Component({
  selector: 'app-catalogos',
  imports: [MatTabsModule, MatTableModule, MatButtonModule, MatIconModule, MatSlideToggleModule,
    EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Catálogos" icono="category"
                           subtitulo="Tipos de vehículo y métodos de pago (compartidos por todos los parqueaderos)" />
    @if (!editable()) {
      <p class="texto-secundario">Solo lectura: los catálogos los administra un usuario con permiso global.</p>
    }
    <mat-tab-group mat-stretch-tabs="false" animationDuration="0ms">
      <mat-tab label="Tipos de vehículo">
        <div class="acciones-form" style="justify-content: flex-start; margin: 16px 0">
          @if (editable()) {
            <button mat-flat-button (click)="editarTipo(null)"><mat-icon>add</mat-icon>Nuevo tipo</button>
          }
        </div>
        <div class="tarjeta-tabla">
          <div class="tabla-scroll">
            <table mat-table [dataSource]="tipos()">
              <ng-container matColumnDef="icono">
                <th mat-header-cell *matHeaderCellDef></th>
                <td mat-cell *matCellDef="let t"><mat-icon>{{ t.icono || 'directions_car' }}</mat-icon></td>
              </ng-container>
              <ng-container matColumnDef="codigo">
                <th mat-header-cell *matHeaderCellDef>Código</th>
                <td mat-cell *matCellDef="let t" class="monoespaciado">{{ t.codigo }}</td>
              </ng-container>
              <ng-container matColumnDef="nombre">
                <th mat-header-cell *matHeaderCellDef>Nombre</th>
                <td mat-cell *matCellDef="let t">{{ t.nombre }}
                  @if (t.descripcion) { <div class="texto-secundario">{{ t.descripcion }}</div> }
                </td>
              </ng-container>
              <ng-container matColumnDef="orden">
                <th mat-header-cell *matHeaderCellDef>Orden</th>
                <td mat-cell *matCellDef="let t">{{ t.orden }}</td>
              </ng-container>
              <ng-container matColumnDef="estado">
                <th mat-header-cell *matHeaderCellDef>Activo</th>
                <td mat-cell *matCellDef="let t">
                  @if (editable()) {
                    <mat-slide-toggle [checked]="t.activo" (change)="estadoTipo(t, $event.checked)" />
                  } @else {
                    <app-estado-chip [texto]="t.activo ? 'Activo' : 'Inactivo'" [activo]="t.activo" />
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="acciones">
                <th mat-header-cell *matHeaderCellDef></th>
                <td mat-cell *matCellDef="let t" class="celda-acciones">
                  @if (editable()) {
                    <button mat-icon-button (click)="editarTipo(t)" aria-label="Editar"><mat-icon>edit</mat-icon></button>
                  }
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="colTipos"></tr>
              <tr mat-row *matRowDef="let row; columns: colTipos"></tr>
            </table>
          </div>
        </div>
      </mat-tab>

      <mat-tab label="Métodos de pago">
        <div class="acciones-form" style="justify-content: flex-start; margin: 16px 0">
          @if (editable()) {
            <button mat-flat-button (click)="editarMetodo(null)"><mat-icon>add</mat-icon>Nuevo método</button>
          }
        </div>
        <div class="tarjeta-tabla">
          <div class="tabla-scroll">
            <table mat-table [dataSource]="metodos()">
              <ng-container matColumnDef="codigo">
                <th mat-header-cell *matHeaderCellDef>Código</th>
                <td mat-cell *matCellDef="let m" class="monoespaciado">{{ m.codigo }}</td>
              </ng-container>
              <ng-container matColumnDef="nombre">
                <th mat-header-cell *matHeaderCellDef>Nombre</th>
                <td mat-cell *matCellDef="let m">{{ m.nombre }}</td>
              </ng-container>
              <ng-container matColumnDef="categoria">
                <th mat-header-cell *matHeaderCellDef>Categoría</th>
                <td mat-cell *matCellDef="let m">{{ m.categoria }}</td>
              </ng-container>
              <ng-container matColumnDef="opciones">
                <th mat-header-cell *matHeaderCellDef>Opciones</th>
                <td mat-cell *matCellDef="let m" class="texto-secundario">
                  {{ m.requiereReferencia ? 'Referencia' : '' }}{{ m.requiereReferencia && m.permiteVuelto ? ' · ' : '' }}{{ m.permiteVuelto ? 'Vuelto' : '' }}
                </td>
              </ng-container>
              <ng-container matColumnDef="estado">
                <th mat-header-cell *matHeaderCellDef>Activo</th>
                <td mat-cell *matCellDef="let m">
                  @if (editable()) {
                    <mat-slide-toggle [checked]="m.activo" (change)="estadoMetodo(m, $event.checked)" />
                  } @else {
                    <app-estado-chip [texto]="m.activo ? 'Activo' : 'Inactivo'" [activo]="m.activo" />
                  }
                </td>
              </ng-container>
              <ng-container matColumnDef="acciones">
                <th mat-header-cell *matHeaderCellDef></th>
                <td mat-cell *matCellDef="let m" class="celda-acciones">
                  @if (editable()) {
                    <button mat-icon-button (click)="editarMetodo(m)" aria-label="Editar"><mat-icon>edit</mat-icon></button>
                  }
                </td>
              </ng-container>
              <tr mat-header-row *matHeaderRowDef="colMetodos"></tr>
              <tr mat-row *matRowDef="let row; columns: colMetodos"></tr>
            </table>
          </div>
        </div>
      </mat-tab>
    </mat-tab-group>
  `,
})
export class Catalogos implements OnInit {
  private readonly api = inject(CatalogosApi);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly notificacion = inject(NotificacionService);

  protected readonly colTipos = ['icono', 'codigo', 'nombre', 'orden', 'estado', 'acciones'];
  protected readonly colMetodos = ['codigo', 'nombre', 'categoria', 'opciones', 'estado', 'acciones'];
  protected readonly tipos = signal<TipoVehiculo[]>([]);
  protected readonly metodos = signal<MetodoPago[]>([]);
  protected readonly editable = computed(() =>
    this.auth.usuario()?.permisosGlobales.includes(P.CONFIG_GESTIONAR) ?? false);

  ngOnInit(): void {
    this.cargar();
  }

  protected editarTipo(t: TipoVehiculo | null): void {
    this.dialog.open(TipoVehiculoDialogo, { data: t, width: '560px' }).afterClosed().subscribe((r) => {
      if (r) {
        this.notificacion.exito('Tipo de vehículo guardado');
        this.cargar();
      }
    });
  }

  protected editarMetodo(m: MetodoPago | null): void {
    this.dialog.open(MetodoPagoDialogo, { data: m, width: '560px' }).afterClosed().subscribe((r) => {
      if (r) {
        this.notificacion.exito('Método de pago guardado');
        this.cargar();
      }
    });
  }

  protected estadoTipo(t: TipoVehiculo, activo: boolean): void {
    this.api.estadoTipo(t.id, activo).subscribe({
      next: (r) => this.tipos.update((l) => l.map((x) => (x.id === r.id ? r : x))),
      error: () => this.cargar(),
    });
  }

  protected estadoMetodo(m: MetodoPago, activo: boolean): void {
    this.api.estadoMetodo(m.id, activo).subscribe({
      next: (r) => this.metodos.update((l) => l.map((x) => (x.id === r.id ? r : x))),
      error: () => this.cargar(),
    });
  }

  private cargar(): void {
    this.api.tiposVehiculo(false).subscribe((t) => this.tipos.set(t));
    this.api.metodosPago(false).subscribe((m) => this.metodos.set(m));
  }
}
