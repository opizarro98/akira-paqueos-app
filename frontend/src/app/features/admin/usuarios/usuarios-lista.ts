import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSortModule, Sort } from '@angular/material/sort';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { debounceTime, distinctUntilChanged } from 'rxjs';
import { UsuarioResumen, UsuariosApi } from '../../../core/api/usuarios.api';
import { AuthService } from '../../../core/auth/auth.service';
import { P } from '../../../core/auth/permisos';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';

@Component({
  selector: 'app-usuarios-lista',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MatTableModule, MatPaginatorModule, MatSortModule,
    MatFormFieldModule, MatInputModule, MatIconModule, MatButtonModule, MatProgressBarModule, EncabezadoPagina,
    EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Usuarios" icono="group" subtitulo="Cuentas de acceso y sus roles por parqueadero">
      @if (puedeGestionar) {
        <a mat-flat-button routerLink="nuevo"><mat-icon>person_add</mat-icon>Nuevo usuario</a>
      }
    </app-encabezado-pagina>

    <div class="tarjeta-tabla">
      <div class="barra-filtros">
        <mat-form-field class="busqueda">
          <mat-icon matPrefix>search</mat-icon>
          <mat-label>Buscar por nombre, usuario o correo</mat-label>
          <input matInput [formControl]="busqueda" />
        </mat-form-field>
      </div>
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <div class="tabla-scroll">
        <table mat-table [dataSource]="usuarios()" matSort matSortActive="username" matSortDirection="asc"
               (matSortChange)="ordenar($event)">
          <ng-container matColumnDef="username">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Usuario</th>
            <td mat-cell *matCellDef="let u">
              <strong>{{ u.nombres }} {{ u.apellidos }}</strong>
              <div class="texto-secundario">{{ u.username }}</div>
            </td>
          </ng-container>
          <ng-container matColumnDef="email">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Correo</th>
            <td mat-cell *matCellDef="let u">{{ u.email }}</td>
          </ng-container>
          <ng-container matColumnDef="ultimoAcceso">
            <th mat-header-cell *matHeaderCellDef mat-sort-header>Último acceso</th>
            <td mat-cell *matCellDef="let u">{{ (u.ultimoAcceso | date: 'short') ?? 'Nunca' }}</td>
          </ng-container>
          <ng-container matColumnDef="estado">
            <th mat-header-cell *matHeaderCellDef>Estado</th>
            <td mat-cell *matCellDef="let u">
              @if (u.bloqueado) {
                <app-estado-chip texto="Bloqueado" tono="peligro" />
              } @else {
                <app-estado-chip [texto]="u.activo ? 'Activo' : 'Inactivo'" [activo]="u.activo" />
              }
            </td>
          </ng-container>
          <ng-container matColumnDef="acciones">
            <th mat-header-cell *matHeaderCellDef></th>
            <td mat-cell *matCellDef="let u" class="celda-acciones"><mat-icon>chevron_right</mat-icon></td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columnas"></tr>
          <tr mat-row *matRowDef="let row; columns: columnas" class="fila-clic" (click)="abrir(row)"></tr>
          <tr class="mat-row" *matNoDataRow><td class="vacio" [attr.colspan]="columnas.length">Sin resultados</td></tr>
        </table>
      </div>
      <mat-paginator [length]="total()" [pageSize]="tamano" [pageIndex]="pagina" [pageSizeOptions]="[10, 20, 50]"
                     (page)="paginar($event)" showFirstLastButtons />
    </div>
  `,
  styles: `.fila-clic { cursor: pointer; }`,
})
export class UsuariosLista implements OnInit {
  private readonly api = inject(UsuariosApi);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly puedeGestionar = inject(AuthService).tienePermiso(P.USUARIO_GESTIONAR);

  protected readonly columnas = ['username', 'email', 'ultimoAcceso', 'estado', 'acciones'];
  protected readonly usuarios = signal<UsuarioResumen[]>([]);
  protected readonly total = signal(0);
  protected readonly cargando = signal(false);
  protected readonly busqueda = new FormControl('', { nonNullable: true });
  protected pagina = 0;
  protected tamano = 20;
  private orden = 'username,asc';

  ngOnInit(): void {
    this.busqueda.valueChanges.pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.pagina = 0;
        this.cargar();
      });
    this.cargar();
  }

  protected paginar(e: PageEvent): void {
    this.pagina = e.pageIndex;
    this.tamano = e.pageSize;
    this.cargar();
  }

  protected ordenar(s: Sort): void {
    this.orden = s.direction ? `${s.active},${s.direction}` : 'username,asc';
    this.cargar();
  }

  protected abrir(u: UsuarioResumen): void {
    this.router.navigate(['/admin/usuarios', u.id]);
  }

  private cargar(): void {
    this.cargando.set(true);
    this.api.buscar(this.busqueda.value.trim(), this.pagina, this.tamano, this.orden).subscribe({
      next: (p) => {
        this.usuarios.set(p.contenido);
        this.total.set(p.totalElementos);
        this.cargando.set(false);
      },
      error: () => this.cargando.set(false),
    });
  }
}
