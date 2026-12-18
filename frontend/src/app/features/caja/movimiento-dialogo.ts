import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { finalize } from 'rxjs';
import { CajasApi, MovimientoCaja, Naturaleza, TIPOS_MOVIMIENTO, TipoMovimiento } from '../../core/api/cajas.api';
import { AuthService } from '../../core/auth/auth.service';
import { P } from '../../core/auth/permisos';
import { AutorizacionFlujo } from '../../core/ui/autorizacion.service';

interface OpcionTipo {
  tipo: TipoMovimiento;
  ayuda: string;
  autorizacion: boolean;
}

const OPCIONES: OpcionTipo[] = [
  { tipo: 'RETIRO', ayuda: 'Dinero que se saca de la caja (depósito, entrega a tesorería).', autorizacion: false },
  { tipo: 'EGRESO', ayuda: 'Pago realizado con dinero de la caja.', autorizacion: false },
  { tipo: 'GASTO_OPERATIVO', ayuda: 'Compra menor para la operación (útiles, limpieza).', autorizacion: false },
  { tipo: 'INGRESO_MANUAL', ayuda: 'Dinero que entra sin un cobro (fondo de cambio). Requiere autorización.', autorizacion: true },
  { tipo: 'AJUSTE', ayuda: 'Corrección de efectivo. Requiere autorización.', autorizacion: true },
];

/** Registra un movimiento manual en la caja propia; pide autorización de supervisor si hace falta. */
@Component({
  selector: 'app-movimiento-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatButtonModule, MatButtonToggleModule],
  template: `
    <h2 mat-dialog-title>Registrar movimiento de caja</h2>
    <form [formGroup]="form" (ngSubmit)="guardar()">
      <mat-dialog-content class="grilla">
        <mat-form-field class="ancho-completo">
          <mat-label>Tipo</mat-label>
          <mat-select formControlName="tipo">
            @for (o of opciones(); track o.tipo) {
              <mat-option [value]="o.tipo">{{ etiquetas[o.tipo] }}</mat-option>
            }
          </mat-select>
          <mat-hint>{{ ayuda() }}</mat-hint>
        </mat-form-field>
        @if (tipo() === 'AJUSTE') {
          <mat-button-toggle-group formControlName="naturaleza" class="ancho-completo" aria-label="Sentido del ajuste">
            <mat-button-toggle value="ENTRADA">Suma efectivo (sobrante)</mat-button-toggle>
            <mat-button-toggle value="SALIDA">Resta efectivo (faltante)</mat-button-toggle>
          </mat-button-toggle-group>
        }
        <mat-form-field>
          <mat-label>Monto</mat-label>
          <span matTextPrefix>$&nbsp;</span>
          <input matInput type="number" min="0.01" step="0.01" formControlName="monto" cdkFocusInitial />
          <mat-error>Ingrese un monto mayor a cero</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Referencia (opcional)</mat-label>
          <input matInput formControlName="referencia" maxlength="100" />
        </mat-form-field>
        <mat-form-field class="ancho-completo">
          <mat-label>Concepto</mat-label>
          <input matInput formControlName="concepto" maxlength="300" />
          <mat-error>Describa el movimiento</mat-error>
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancelar</button>
        <button mat-flat-button type="submit" [disabled]="guardando()">Registrar</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .grilla { display: grid; grid-template-columns: 1fr 1fr; gap: 4px 16px; }
    .ancho-completo { grid-column: 1 / -1; }
    mat-button-toggle-group { margin-bottom: 16px; }
    mat-button-toggle { flex: 1; }
  `,
})
export class MovimientoDialogo {
  private readonly api = inject(CajasApi);
  private readonly auth = inject(AuthService);
  private readonly autorizacion = inject(AutorizacionFlujo);
  private readonly ref = inject(MatDialogRef<MovimientoDialogo, MovimientoCaja>);

  protected readonly etiquetas = TIPOS_MOVIMIENTO;
  /** Egresos, retiros y gastos requieren CAJA_MOVIMIENTO; ingresos manuales y ajustes, autorización. */
  protected readonly opciones = signal(OPCIONES.filter((o) => o.autorizacion || this.auth.tienePermiso(P.CAJA_MOVIMIENTO)));
  protected readonly guardando = signal(false);

  protected readonly form = new FormGroup({
    tipo: new FormControl<TipoMovimiento>(this.opciones()[0]?.tipo ?? 'AJUSTE', { nonNullable: true }),
    naturaleza: new FormControl<Naturaleza>('SALIDA', { nonNullable: true }),
    monto: new FormControl<number | null>(null, [Validators.required, Validators.min(0.01)]),
    concepto: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(300)] }),
    referencia: new FormControl('', { nonNullable: true }),
  });
  protected readonly tipo = toSignal(this.form.controls.tipo.valueChanges, { initialValue: this.form.controls.tipo.value });
  protected readonly ayuda = computed(() => OPCIONES.find((o) => o.tipo === this.tipo())?.ayuda ?? '');

  protected guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const req = {
      tipo: v.tipo,
      naturaleza: v.tipo === 'AJUSTE' ? v.naturaleza : null,
      monto: v.monto!,
      concepto: v.concepto.trim(),
      referencia: v.referencia.trim() || null,
    };
    this.guardando.set(true);
    this.autorizacion.ejecutar((aut) => this.api.registrarMovimiento(req, aut), `Autorizar ${TIPOS_MOVIMIENTO[v.tipo].toLowerCase()}`)
      .pipe(finalize(() => this.guardando.set(false)))
      .subscribe({ next: (m) => this.ref.close(m), error: () => undefined });
  }
}
