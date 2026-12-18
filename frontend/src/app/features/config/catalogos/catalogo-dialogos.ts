import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { CatalogosApi, CategoriaMetodoPago, MetodoPago, TipoVehiculo } from '../../../core/api/catalogos.api';
import { aplicarErroresServidor } from '../../../core/http/problema';

const PATRON_CODIGO = /^[A-Z][A-Z0-9_]{1,29}$/;

@Component({
  selector: 'app-tipo-vehiculo-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <h2 mat-dialog-title>{{ tipo ? 'Editar tipo de vehículo' : 'Nuevo tipo de vehículo' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="grilla-form" id="formTipo" (ngSubmit)="guardar()">
        <mat-form-field>
          <mat-label>Código</mat-label>
          <input matInput formControlName="codigo" class="monoespaciado" />
          <mat-error>{{ form.controls.codigo.getError('servidor') ?? 'Mayúsculas, números y _' }}</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Nombre</mat-label>
          <input matInput formControlName="nombre" />
          <mat-error>Requerido</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Icono (Material Symbols)</mat-label>
          <input matInput formControlName="icono" placeholder="directions_car" />
          @if (form.controls.icono.value) { <mat-icon matSuffix>{{ form.controls.icono.value }}</mat-icon> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Orden</mat-label>
          <input matInput type="number" formControlName="orden" />
        </mat-form-field>
        <mat-form-field class="ancho-completo">
          <mat-label>Descripción</mat-label>
          <input matInput formControlName="descripcion" />
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button type="submit" form="formTipo" [disabled]="guardando()">Guardar</button>
    </mat-dialog-actions>
  `,
})
export class TipoVehiculoDialogo {
  private readonly api = inject(CatalogosApi);
  private readonly ref = inject(MatDialogRef<TipoVehiculoDialogo, TipoVehiculo>);
  protected readonly tipo = inject<TipoVehiculo | null>(MAT_DIALOG_DATA);
  protected readonly guardando = signal(false);
  protected readonly form = inject(NonNullableFormBuilder).group({
    codigo: [this.tipo?.codigo ?? '', [Validators.required, Validators.pattern(PATRON_CODIGO)]],
    nombre: [this.tipo?.nombre ?? '', [Validators.required, Validators.maxLength(100)]],
    descripcion: [this.tipo?.descripcion ?? ''],
    icono: [this.tipo?.icono ?? ''],
    orden: [this.tipo?.orden ?? 0, [Validators.min(0), Validators.max(999)]],
  });

  protected guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    const v = this.form.getRawValue();
    this.api.guardarTipo({ ...v, descripcion: v.descripcion || null, icono: v.icono || null }, this.tipo?.id).subscribe({
      next: (r) => this.ref.close(r),
      error: (err) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.form, err);
      },
    });
  }
}

@Component({
  selector: 'app-metodo-pago-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatCheckboxModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>{{ metodo ? 'Editar método de pago' : 'Nuevo método de pago' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="grilla-form" id="formMetodo" (ngSubmit)="guardar()">
        <mat-form-field>
          <mat-label>Código</mat-label>
          <input matInput formControlName="codigo" class="monoespaciado" />
          <mat-error>{{ form.controls.codigo.getError('servidor') ?? 'Mayúsculas, números y _' }}</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Nombre</mat-label>
          <input matInput formControlName="nombre" />
          <mat-error>Requerido</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Categoría</mat-label>
          <mat-select formControlName="categoria">
            <mat-option value="EFECTIVO">Efectivo</mat-option>
            <mat-option value="TARJETA">Tarjeta</mat-option>
            <mat-option value="TRANSFERENCIA">Transferencia</mat-option>
            <mat-option value="OTRO">Otro</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Orden</mat-label>
          <input matInput type="number" formControlName="orden" />
        </mat-form-field>
        <mat-checkbox formControlName="requiereReferencia">Requiere referencia (nº de voucher, comprobante)</mat-checkbox>
        <mat-checkbox formControlName="permiteVuelto">Permite entregar vuelto</mat-checkbox>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button type="submit" form="formMetodo" [disabled]="guardando()">Guardar</button>
    </mat-dialog-actions>
  `,
})
export class MetodoPagoDialogo {
  private readonly api = inject(CatalogosApi);
  private readonly ref = inject(MatDialogRef<MetodoPagoDialogo, MetodoPago>);
  protected readonly metodo = inject<MetodoPago | null>(MAT_DIALOG_DATA);
  protected readonly guardando = signal(false);
  protected readonly form = inject(NonNullableFormBuilder).group({
    codigo: [this.metodo?.codigo ?? '', [Validators.required, Validators.pattern(PATRON_CODIGO)]],
    nombre: [this.metodo?.nombre ?? '', [Validators.required, Validators.maxLength(100)]],
    categoria: [this.metodo?.categoria ?? ('OTRO' as CategoriaMetodoPago)],
    requiereReferencia: [this.metodo?.requiereReferencia ?? false],
    permiteVuelto: [this.metodo?.permiteVuelto ?? false],
    orden: [this.metodo?.orden ?? 0, [Validators.min(0), Validators.max(999)]],
  });

  protected guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    this.api.guardarMetodo(this.form.getRawValue(), this.metodo?.id).subscribe({
      next: (r) => this.ref.close(r),
      error: (err) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.form, err);
      },
    });
  }
}
