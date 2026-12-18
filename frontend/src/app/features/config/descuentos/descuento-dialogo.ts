import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Descuento, DescuentosApi, TipoDescuento } from '../../../core/api/descuentos.api';
import { aplicarErroresServidor } from '../../../core/http/problema';

export interface DatosDescuento {
  descuento: Descuento | null;
  parqueaderoId: number | null;
  parqueaderoNombre: string;
  permiteGlobal: boolean;
}

@Component({
  selector: 'app-descuento-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatCheckboxModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>{{ datos.descuento ? 'Editar descuento' : 'Nuevo descuento' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="grilla-form" id="formDescuento" (ngSubmit)="guardar()">
        <mat-form-field>
          <mat-label>Código</mat-label>
          <input matInput formControlName="codigo" class="monoespaciado" />
          <mat-error>{{ form.controls.codigo.getError('servidor') ?? 'Mayúsculas, números, _ o - (2-30)' }}</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Nombre</mat-label>
          <input matInput formControlName="nombre" />
          <mat-error>Requerido</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Tipo</mat-label>
          <mat-select formControlName="tipo">
            <mat-option value="PORCENTAJE">Porcentaje</mat-option>
            <mat-option value="MONTO_FIJO">Monto fijo</mat-option>
            <mat-option value="MINUTOS_GRATIS">Minutos gratis</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>{{ etiquetaValor() }}</mat-label>
          <input matInput type="number" step="0.01" formControlName="valor" />
          <mat-error>{{ form.controls.valor.getError('servidor') ?? 'Valor inválido' }}</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Aplica a</mat-label>
          <mat-select formControlName="global">
            <mat-option [value]="false">{{ datos.parqueaderoNombre }}</mat-option>
            @if (datos.permiteGlobal) {
              <mat-option [value]="true">Todos los parqueaderos</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-checkbox formControlName="requiereAutorizacion">Requiere autorización de supervisor</mat-checkbox>
        <mat-form-field>
          <mat-label>Vigente desde</mat-label>
          <input matInput type="date" formControlName="vigenteDesde" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Vigente hasta</mat-label>
          <input matInput type="date" formControlName="vigenteHasta" />
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button type="submit" form="formDescuento" [disabled]="guardando()">Guardar</button>
    </mat-dialog-actions>
  `,
})
export class DescuentoDialogo {
  private readonly api = inject(DescuentosApi);
  private readonly ref = inject(MatDialogRef<DescuentoDialogo, Descuento>);
  protected readonly datos = inject<DatosDescuento>(MAT_DIALOG_DATA);
  protected readonly guardando = signal(false);

  private readonly d = this.datos.descuento;
  protected readonly form = inject(NonNullableFormBuilder).group({
    codigo: [this.d?.codigo ?? '', [Validators.required, Validators.pattern(/^[A-Z0-9_-]{2,30}$/)]],
    nombre: [this.d?.nombre ?? '', [Validators.required, Validators.maxLength(100)]],
    tipo: [this.d?.tipo ?? ('PORCENTAJE' as TipoDescuento)],
    valor: [this.d?.valor ?? 10, [Validators.required, Validators.min(0.01)]],
    global: [this.d ? this.d.parqueaderoId == null : false],
    requiereAutorizacion: [this.d?.requiereAutorizacion ?? false],
    vigenteDesde: [this.d?.vigenteDesde?.slice(0, 10) ?? ''],
    vigenteHasta: [this.d?.vigenteHasta?.slice(0, 10) ?? ''],
  });

  constructor() {
    if (this.d) {
      // El ámbito no se cambia una vez creado
      this.form.controls.global.disable();
    }
  }

  protected etiquetaValor(): string {
    const t = this.form.controls.tipo.value;
    return t === 'PORCENTAJE' ? 'Porcentaje (%)' : t === 'MONTO_FIJO' ? 'Monto ($)' : 'Minutos';
  }

  protected guardar(): void {
    const v = this.form.getRawValue();
    if (v.tipo === 'PORCENTAJE' && v.valor > 100) {
      this.form.controls.valor.setErrors({ servidor: 'Máximo 100%' });
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    const req = {
      parqueaderoId: v.global ? null : (this.d?.parqueaderoId ?? this.datos.parqueaderoId),
      codigo: v.codigo, nombre: v.nombre, tipo: v.tipo, valor: v.valor,
      requiereAutorizacion: v.requiereAutorizacion,
      vigenteDesde: v.vigenteDesde ? new Date(`${v.vigenteDesde}T00:00:00`).toISOString() : null,
      vigenteHasta: v.vigenteHasta ? new Date(`${v.vigenteHasta}T23:59:59`).toISOString() : null,
    };
    this.api.guardar(req, this.d?.id).subscribe({
      next: (r) => this.ref.close(r),
      error: (err) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.form, err);
      },
    });
  }
}
