import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { PermisoInfo, Rol, RolesApi } from '../../../core/api/roles.api';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';
import { RolDialogo } from './rol-dialogo';

@Component({
  selector: 'app-roles',
  imports: [MatTableModule, MatButtonModule, MatIconModule, EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Roles y permisos" icono="admin_panel_settings"
                           subtitulo="Los roles agrupan permisos y son comunes a todos los parqueaderos">
      <button mat-flat-button (click)="abrir()"><mat-icon>add</mat-icon>Nuevo rol</button>
    </app-encabezado-pagina>
    <div class="tarjeta-tabla tabla-scroll">
      <table mat-table [dataSource]="roles()">
        <ng-container matColumnDef="nombre">
          <th mat-header-cell *matHeaderCellDef>Rol</th>
          <td mat-cell *matCellDef="let r">
            <strong>{{ r.nombre }}</strong>
            <div class="texto-secundario">{{ r.descripcion }}</div>
          </td>
        </ng-container>
        <ng-container matColumnDef="alcance">
          <th mat-header-cell *matHeaderCellDef>Alcance</th>
          <td mat-cell *matCellDef="let r">
            <app-estado-chip [texto]="r.alcance === 'GLOBAL' ? 'Global' : 'Por parqueadero'" [tono]="r.alcance === 'GLOBAL' ? 'info' : 'neutro'" />
          </td>
        </ng-container>
        <ng-container matColumnDef="permisos">
          <th mat-header-cell *matHeaderCellDef>Permisos</th>
          <td mat-cell *matCellDef="let r">{{ r.permisos.length }} de {{ permisos().length }}</td>
        </ng-container>
        <ng-container matColumnDef="estado">
          <th mat-header-cell *matHeaderCellDef>Estado</th>
          <td mat-cell *matCellDef="let r">
            @if (r.sistema) { <app-estado-chip texto="Sistema" tono="info" /> }
            <app-estado-chip [texto]="r.activo ? 'Activo' : 'Inactivo'" [activo]="r.activo" />
          </td>
        </ng-container>
        <ng-container matColumnDef="acciones">
          <th mat-header-cell *matHeaderCellDef></th>
          <td mat-cell *matCellDef="let r" class="celda-acciones">
            @if (r.codigo !== 'SUPER_ADMIN') {
              <button mat-icon-button (click)="abrir(r)" aria-label="Editar"><mat-icon>edit</mat-icon></button>
            }
          </td>
        </ng-container>
        <tr mat-header-row *matHeaderRowDef="columnas"></tr>
        <tr mat-row *matRowDef="let row; columns: columnas"></tr>
      </table>
    </div>
  `,
})
export class Roles implements OnInit {
  private readonly api = inject(RolesApi);
  private readonly dialog = inject(MatDialog);
  private readonly notificacion = inject(NotificacionService);
  protected readonly columnas = ['nombre', 'alcance', 'permisos', 'estado', 'acciones'];
  protected readonly roles = signal<Rol[]>([]);
  protected readonly permisos = signal<PermisoInfo[]>([]);

  ngOnInit(): void {
    this.api.permisos().subscribe((p) => this.permisos.set(p));
    this.cargar();
  }

  protected abrir(rol?: Rol): void {
    this.dialog.open(RolDialogo, { data: { rol: rol ?? null, permisos: this.permisos() }, width: '760px' })
      .afterClosed().subscribe((r) => {
        if (r) {
          this.notificacion.exito(rol ? 'Rol actualizado' : 'Rol creado');
          this.cargar();
        }
      });
  }

  private cargar(): void {
    this.api.listar().subscribe((r) => this.roles.set(r));
  }
}
