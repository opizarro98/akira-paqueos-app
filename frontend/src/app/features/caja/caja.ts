import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { CajaDetalle, CajasApi } from '../../core/api/cajas.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { ImpresionService } from '../../core/ui/impresion.service';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { CajaPanel } from './caja-panel';

/** Caja del usuario: apertura si no tiene una abierta; si la tiene, su panel de operación. */
@Component({
  selector: 'app-caja',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule,
    MatButtonModule, MatIconModule, MatProgressBarModule, EncabezadoPagina, CajaPanel],
  template: `
    <app-encabezado-pagina titulo="Mi caja" icono="account_balance_wallet"
                           [subtitulo]="auth.parqueaderoActual()?.nombre ?? ''">
      <a mat-stroked-button routerLink="/caja/historial"><mat-icon>history</mat-icon>Historial de cajas</a>
    </app-encabezado-pagina>

    @if (cargando()) {
      <mat-progress-bar mode="indeterminate" />
    } @else if (detalle(); as d) {
      <app-caja-panel [detalle]="d" (cambio)="cargar()" (cerrada)="alCerrar($event)" />
    } @else if (puedeOperar()) {
      <mat-card appearance="outlined" class="apertura">
        <mat-card-content>
          <h2><mat-icon>lock_open</mat-icon>Apertura de caja</h2>
          <p class="texto-secundario">
            Cuente el dinero con el que inicia el turno (fondo de cambio). Todos sus cobros quedarán registrados en esta caja
            hasta que la cierre con el arqueo.
          </p>
          <form [formGroup]="form" (ngSubmit)="abrir()">
            <mat-form-field class="ancho-completo monto">
              <mat-label>Monto inicial</mat-label>
              <span matTextPrefix>$&nbsp;</span>
              <input matInput type="number" min="0" step="0.01" formControlName="montoInicial" autofocus />
              <mat-error>Ingrese el monto inicial (puede ser 0)</mat-error>
            </mat-form-field>
            <mat-form-field class="ancho-completo">
              <mat-label>Observaciones (opcional)</mat-label>
              <input matInput formControlName="observaciones" maxlength="500" />
            </mat-form-field>
            <div class="resumen-apertura texto-secundario">
              Cajero: <strong>{{ auth.usuario()?.nombres }} {{ auth.usuario()?.apellidos }}</strong>
              · {{ ahora | date: 'short' }}
            </div>
            <button mat-flat-button type="submit" class="boton-abrir" [disabled]="abriendo()">
              <mat-icon>point_of_sale</mat-icon>ABRIR CAJA CON {{ (form.value.montoInicial ?? 0) | currency: 'USD' }}
            </button>
          </form>
        </mat-card-content>
      </mat-card>
    } @else {
      <mat-card appearance="outlined">
        <mat-card-content class="vacio">
          <mat-icon>supervisor_account</mat-icon>
          <p>Su usuario supervisa cajas pero no opera una. Revise las cajas abiertas y cerradas en el historial.</p>
          <a mat-flat-button routerLink="/caja/historial">Ver historial de cajas</a>
        </mat-card-content>
      </mat-card>
    }
  `,
  styles: `
    .apertura { max-width: 560px; }
    h2 { display: flex; align-items: center; gap: 8px; margin-top: 0; }
    .monto input { font-size: 26px; }
    .resumen-apertura { margin: 0 0 16px; }
    .boton-abrir { width: 100%; height: 56px; font-size: 17px; font-weight: 700; }
    .ancho-completo { width: 100%; }
    .vacio { display: flex; flex-direction: column; align-items: center; gap: 8px; text-align: center; padding: 32px; }
  `,
})
export class Caja {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(CajasApi);
  private readonly router = inject(Router);
  private readonly impresion = inject(ImpresionService);
  private readonly notificacion = inject(NotificacionService);

  protected readonly detalle = signal<CajaDetalle | null>(null);
  protected readonly cargando = signal(true);
  protected readonly abriendo = signal(false);
  protected readonly puedeOperar = computed(() => this.auth.tienePermiso(P.CAJA_OPERAR));
  protected readonly ahora = new Date();
  protected readonly form = new FormGroup({
    montoInicial: new FormControl<number | null>(null, [Validators.required, Validators.min(0)]),
    observaciones: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    effect(() => {
      if (this.auth.parqueaderoId() != null) {
        this.cargar();
      }
    });
  }

  cargar(): void {
    this.api.actual().subscribe({
      next: (d) => {
        this.detalle.set(d);
        this.cargando.set(false);
      },
      error: () => this.cargando.set(false),
    });
  }

  protected abrir(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.abriendo.set(true);
    this.api.abrir(v.montoInicial!, v.observaciones.trim() || null).subscribe({
      next: (d) => {
        this.abriendo.set(false);
        this.detalle.set(d);
        this.form.reset({ montoInicial: null, observaciones: '' });
        this.notificacion.exito(`Caja ${d.caja.numero} abierta`);
      },
      error: () => this.abriendo.set(false),
    });
  }

  /** Tras el cierre se imprime el reporte y se muestra la caja cerrada. */
  protected alCerrar(d: CajaDetalle): void {
    this.api.movimientos(d.caja.id).subscribe((m) => this.impresion.imprimirCierre(d, m));
    this.router.navigate(['/caja', d.caja.id]);
  }
}
