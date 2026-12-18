import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { CajaHistorial, CajasApi, EstadoCaja } from '../../core/api/cajas.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../shared/estado-chip/estado-chip';

/** Historial de aperturas y cierres con sus diferencias. */
@Component({
  selector: 'app-cajas-historial',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule, RouterLink, MatTableModule, MatPaginatorModule,
    MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule, MatIconModule, MatProgressBarModule,
    EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Historial de cajas" icono="history"
                           [subtitulo]="supervisa ? 'Cajas de todos los cajeros del parqueadero' : 'Sus aperturas y cierres'">
      @if (opera) { <a mat-stroked-button routerLink="/caja"><mat-icon>account_balance_wallet</mat-icon>Mi caja</a> }
    </app-encabezado-pagina>

    <div class="barra-filtros">
      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Estado</mat-label>
        <mat-select [formControl]="estado">
          <mat-option [value]="null">Todas</mat-option>
          <mat-option value="ABIERTA">Abiertas</mat-option>
          <mat-option value="CERRADA">Cerradas</mat-option>
        </mat-select>
      </mat-form-field>
      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Apertura desde</mat-label>
        <input matInput type="date" [formControl]="desde" />
      </mat-form-field>
      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Apertura hasta</mat-label>
        <input matInput type="date" [formControl]="hasta" />
      </mat-form-field>
    </div>

    <div class="tarjeta-tabla">
      @if (cargando()) { <mat-progress-bar mode="indeterminate" /> }
      <div class="tabla-scroll">
        <table mat-table [dataSource]="cajas()">
          <ng-container matColumnDef="numero">
            <th mat-header-cell *matHeaderCellDef>Caja</th>
            <td mat-cell *matCellDef="let c" class="monoespaciado">{{ c.numero }}</td>
          </ng-container>
          <ng-container matColumnDef="cajero">
            <th mat-header-cell *matHeaderCellDef>Cajero</th>
            <td mat-cell *matCellDef="let c">{{ c.usuarioNombre }}<div class="texto-secundario">{{ c.usuario }}</div></td>
          </ng-container>
          <ng-container matColumnDef="estado">
            <th mat-header-cell *matHeaderCellDef>Estado</th>
            <td mat-cell *matCellDef="let c"><app-estado-chip [texto]="c.estado" [tono]="c.estado === 'ABIERTA' ? 'exito' : 'neutro'" /></td>
          </ng-container>
          <ng-container matColumnDef="apertura">
            <th mat-header-cell *matHeaderCellDef>Apertura</th>
            <td mat-cell *matCellDef="let c">{{ c.fechaApertura | date: 'short' }}</td>
          </ng-container>
          <ng-container matColumnDef="cierre">
            <th mat-header-cell *matHeaderCellDef>Cierre</th>
            <td mat-cell *matCellDef="let c">{{ c.fechaCierre ? (c.fechaCierre | date: 'short') : '—' }}</td>
          </ng-container>
          <ng-container matColumnDef="inicial">
            <th mat-header-cell *matHeaderCellDef class="importe">Inicial</th>
            <td mat-cell *matCellDef="let c" class="importe">{{ c.montoInicial | currency: 'USD' }}</td>
          </ng-container>
          <ng-container matColumnDef="esperado">
            <th mat-header-cell *matHeaderCellDef class="importe">Esperado</th>
            <td mat-cell *matCellDef="let c" class="importe">{{ c.saldoEsperado != null ? (c.saldoEsperado | currency: 'USD') : '—' }}</td>
          </ng-container>
          <ng-container matColumnDef="declarado">
            <th mat-header-cell *matHeaderCellDef class="importe">Contado</th>
            <td mat-cell *matCellDef="let c" class="importe">{{ c.saldoDeclarado != null ? (c.saldoDeclarado | currency: 'USD') : '—' }}</td>
          </ng-container>
          <ng-container matColumnDef="diferencia">
            <th mat-header-cell *matHeaderCellDef class="importe">Diferencia</th>
            <td mat-cell *matCellDef="let c" class="importe" [class.descuadre]="c.diferencia != null && c.diferencia !== 0">
              {{ c.diferencia != null ? (c.diferencia | currency: 'USD') : '—' }}
            </td>
          </ng-container>
          <ng-container matColumnDef="tickets">
            <th mat-header-cell *matHeaderCellDef class="importe">Cobros</th>
            <td mat-cell *matCellDef="let c" class="importe">{{ c.cantidadTickets ?? '—' }}</td>
          </ng-container>
          <tr mat-header-row *matHeaderRowDef="columnas"></tr>
          <tr mat-row *matRowDef="let row; columns: columnas" class="fila-clic" (click)="abrir(row)"></tr>
          <tr class="mat-row" *matNoDataRow><td class="vacio" [attr.colspan]="columnas.length">No hay cajas con estos filtros</td></tr>
        </table>
      </div>
      <mat-paginator [length]="total()" [pageIndex]="pagina()" [pageSize]="tamano()" [pageSizeOptions]="[10, 20, 50]"
                     (page)="paginar($event)" showFirstLastButtons />
    </div>
  `,
  styles: `
    .importe { text-align: right; white-space: nowrap; font-variant-numeric: tabular-nums; }
    .descuadre { color: #a4161a; font-weight: 600; }
    .fila-clic { cursor: pointer; }
    .fila-clic:hover { background: var(--mat-sys-surface-container-low); }
  `,
})
export class CajasHistorial {
  private readonly api = inject(CajasApi);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly supervisa = this.auth.tienePermiso(P.CAJA_SUPERVISAR);
  protected readonly opera = this.auth.tienePermiso(P.CAJA_OPERAR);
  protected readonly columnas = ['numero', 'cajero', 'estado', 'apertura', 'cierre', 'inicial', 'esperado', 'declarado',
    'diferencia', 'tickets'];
  protected readonly estado = new FormControl<EstadoCaja | null>(null);
  protected readonly desde = new FormControl('', { nonNullable: true });
  protected readonly hasta = new FormControl('', { nonNullable: true });

  protected readonly cajas = signal<CajaHistorial[]>([]);
  protected readonly total = signal(0);
  protected readonly pagina = signal(0);
  protected readonly tamano = signal(20);
  protected readonly cargando = signal(false);

  constructor() {
    const reiniciar = () => {
      this.pagina.set(0);
      this.cargar();
    };
    this.estado.valueChanges.subscribe(reiniciar);
    this.desde.valueChanges.subscribe(reiniciar);
    this.hasta.valueChanges.subscribe(reiniciar);
    effect(() => {
      if (this.auth.parqueaderoId() != null) {
        this.cargar();
      }
    });
  }

  protected paginar(e: PageEvent): void {
    this.pagina.set(e.pageIndex);
    this.tamano.set(e.pageSize);
    this.cargar();
  }

  protected abrir(c: CajaHistorial): void {
    this.router.navigate(['/caja', c.id]);
  }

  private cargar(): void {
    this.cargando.set(true);
    this.api.listar({
      estado: this.estado.value,
      desde: this.desde.value ? new Date(`${this.desde.value}T00:00:00`).toISOString() : null,
      hasta: this.hasta.value ? new Date(`${this.hasta.value}T23:59:59.999`).toISOString() : null,
      page: this.pagina(),
      size: this.tamano(),
    }).subscribe({
      next: (p) => {
        this.cajas.set(p.contenido);
        this.total.set(p.totalElementos);
        this.cargando.set(false);
      },
      error: () => this.cargando.set(false),
    });
  }
}
