import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Empresa, EmpresasApi } from '../../../core/api/empresas.api';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';
import { EmpresaDialogo } from './empresa-dialogo';

@Component({
  selector: 'app-empresas',
  imports: [MatTableModule, MatButtonModule, MatIconModule, MatMenuModule, MatProgressBarModule, EncabezadoPagina,
    EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Empresas" icono="business" subtitulo="Empresas propietarias de los parqueaderos">
      <button mat-flat-button (click)="abrir()"><mat-icon>add</mat-icon>Nueva empresa</button>
    </app-encabezado-pagina>

    <div class="tarjeta-tabla">
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <div class="tabla-scroll">
        <table mat-table [dataSource]="empresas()">
          <ng-container matColumnDef="nombre">
            <th mat-header-cell *matHeaderCellDef>Empresa</th>
            <td mat-cell *matCellDef="let e">
              <strong>{{ e.nombreComercial }}</strong>
              <div class="texto-secundario">{{ e.razonSocial }}</div>
            </td>
          </ng-container>
          <ng-container matColumnDef="ruc">
            <th mat-header-cell *matHeaderCellDef>RUC</th>
            <td mat-cell *matCellDef="let e" class="monoespaciado">{{ e.ruc }}</td>
          </ng-container>
          <ng-container matColumnDef="contacto">
            <th mat-header-cell *matHeaderCellDef>Contacto</th>
            <td mat-cell *matCellDef="let e">
              {{ e.email ?? '—' }}<div class="texto-secundario">{{ e.telefono }}</div>
            </td>
          </ng-container>
          <ng-container matColumnDef="estado">
            <th mat-header-cell *matHeaderCellDef>Estado</th>
            <td mat-cell *matCellDef="let e"><app-estado-chip [texto]="e.activo ? 'Activa' : 'Inactiva'" [activo]="e.activo" /></td>
          </ng-container>
          <ng-container matColumnDef="acciones">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let e" class="celda-acciones">
              <button mat-icon-button [matMenuTriggerFor]="menu" aria-label="Acciones"><mat-icon>more_vert</mat-icon></button>
              <mat-menu #menu="matMenu">
                <button mat-menu-item (click)="abrir(e)"><mat-icon>edit</mat-icon>Editar</button>
                <button mat-menu-item (click)="cambiarEstado(e)">
                  <mat-icon>{{ e.activo ? 'block' : 'check_circle' }}</mat-icon>{{ e.activo ? 'Desactivar' : 'Activar' }}
                </button>
              </mat-menu>
            </td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columnas"></tr>
          <tr mat-row *matRowDef="let row; columns: columnas"></tr>
          <tr class="mat-row" *matNoDataRow><td class="vacio" [attr.colspan]="columnas.length">No hay empresas registradas</td></tr>
        </table>
      </div>
    </div>
  `,
})
export class Empresas implements OnInit {
  private readonly api = inject(EmpresasApi);
  private readonly dialog = inject(MatDialog);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly notificacion = inject(NotificacionService);

  protected readonly columnas = ['nombre', 'ruc', 'contacto', 'estado', 'acciones'];
  protected readonly empresas = signal<Empresa[]>([]);
  protected readonly cargando = signal(true);

  ngOnInit(): void {
    this.cargar();
  }

  protected abrir(empresa?: Empresa): void {
    this.dialog.open(EmpresaDialogo, { data: empresa ?? null, width: '640px' }).afterClosed().subscribe((r) => {
      if (r) {
        this.notificacion.exito(empresa ? 'Empresa actualizada' : 'Empresa creada');
        this.cargar();
      }
    });
  }

  protected cambiarEstado(e: Empresa): void {
    this.confirmacion.confirmar({
      titulo: e.activo ? 'Desactivar empresa' : 'Activar empresa',
      mensaje: `¿${e.activo ? 'Desactivar' : 'Activar'} ${e.nombreComercial}?`,
      peligro: e.activo,
    }).subscribe((ok) => {
      if (ok) {
        this.api.cambiarEstado(e.id, !e.activo).subscribe(() => this.cargar());
      }
    });
  }

  private cargar(): void {
    this.cargando.set(true);
    this.api.listar().subscribe({
      next: (e) => {
        this.empresas.set(e);
        this.cargando.set(false);
      },
      error: () => this.cargando.set(false),
    });
  }
}
