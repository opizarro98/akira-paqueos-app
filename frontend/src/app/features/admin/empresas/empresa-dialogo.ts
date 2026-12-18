import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Empresa, EmpresasApi } from '../../../core/api/empresas.api';
import { aplicarErroresServidor } from '../../../core/http/problema';

@Component({
  selector: 'app-empresa-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>{{ empresa ? 'Editar empresa' : 'Nueva empresa' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="grilla-form" id="formEmpresa" (ngSubmit)="guardar()">
        <mat-form-field class="ancho-completo">
          <mat-label>Razón social</mat-label>
          <input matInput formControlName="razonSocial" />
          <mat-error>Requerido</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Nombre comercial</mat-label>
          <input matInput formControlName="nombreComercial" />
          <mat-error>Requerido</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>RUC</mat-label>
          <input matInput formControlName="ruc" maxlength="20" />
          <mat-error>{{ form.controls.ruc.getError('servidor') ?? 'RUC inválido' }}</mat-error>
        </mat-form-field>
        <mat-form-field class="ancho-completo">
          <mat-label>Dirección</mat-label>
          <input matInput formControlName="direccion" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Teléfono</mat-label>
          <input matInput formControlName="telefono" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Correo</mat-label>
          <input matInput type="email" formControlName="email" />
          <mat-error>Correo inválido</mat-error>
        </mat-form-field>
        <mat-form-field class="ancho-completo">
          <mat-label>URL del logo</mat-label>
          <input matInput formControlName="logoUrl" placeholder="https://..." />
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button type="submit" form="formEmpresa" [disabled]="guardando()">Guardar</button>
    </mat-dialog-actions>
  `,
})
export class EmpresaDialogo {
  private readonly api = inject(EmpresasApi);
  private readonly ref = inject(MatDialogRef<EmpresaDialogo, Empresa>);
  protected readonly empresa = inject<Empresa | null>(MAT_DIALOG_DATA);
  protected readonly guardando = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    razonSocial: [this.empresa?.razonSocial ?? '', [Validators.required, Validators.maxLength(200)]],
    nombreComercial: [this.empresa?.nombreComercial ?? '', [Validators.required, Validators.maxLength(200)]],
    ruc: [this.empresa?.ruc ?? '', [Validators.required, Validators.pattern(/^[0-9A-Za-z-]{5,20}$/)]],
    direccion: [this.empresa?.direccion ?? ''],
    telefono: [this.empresa?.telefono ?? ''],
    email: [this.empresa?.email ?? '', Validators.email],
    logoUrl: [this.empresa?.logoUrl ?? ''],
  });

  protected guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    const v = this.form.getRawValue();
    const req = { ...v, direccion: v.direccion || null, telefono: v.telefono || null, email: v.email || null,
      logoUrl: v.logoUrl || null };
    const op = this.empresa ? this.api.actualizar(this.empresa.id, req) : this.api.crear(req);
    op.subscribe({
      next: (e) => this.ref.close(e),
      error: (err) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.form, err);
      },
    });
  }
}
