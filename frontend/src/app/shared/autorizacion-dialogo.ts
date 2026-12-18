import { Component, inject } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Autorizacion } from '../core/api/cajas.api';

export interface DatosAutorizacion {
  titulo: string;
  mensaje: string;
  error?: boolean;
}

/** Pide usuario y contraseña de un supervisor para autorizar una operación. */
@Component({
  selector: 'app-autorizacion-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <h2 mat-dialog-title><mat-icon class="icono">admin_panel_settings</mat-icon>{{ datos.titulo }}</h2>
    <form [formGroup]="form" (ngSubmit)="confirmar()">
      <mat-dialog-content>
        <p class="mensaje" [class.error]="datos.error">{{ datos.mensaje }}</p>
        <mat-form-field class="ancho-completo">
          <mat-label>Usuario del supervisor</mat-label>
          <input matInput formControlName="usuario" autocomplete="off" cdkFocusInitial />
        </mat-form-field>
        <mat-form-field class="ancho-completo">
          <mat-label>Contraseña</mat-label>
          <input matInput type="password" formControlName="password" autocomplete="off" />
        </mat-form-field>
        <p class="texto-secundario">La autorización queda registrada en auditoría con el usuario que autoriza.</p>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancelar</button>
        <button mat-flat-button type="submit" [disabled]="form.invalid">Autorizar</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    h2 { display: flex; align-items: center; gap: 8px; }
    .mensaje.error { color: var(--mat-sys-error); }
    .texto-secundario { font-size: 12px; margin: 0; }
  `,
})
export class AutorizacionDialogo {
  protected readonly datos = inject<DatosAutorizacion>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<AutorizacionDialogo, Autorizacion>);
  protected readonly form = new FormGroup({
    usuario: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  protected confirmar(): void {
    if (this.form.valid) {
      this.ref.close(this.form.getRawValue());
    }
  }
}
