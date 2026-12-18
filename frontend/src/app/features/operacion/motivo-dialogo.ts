import { Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface DatosMotivo {
  titulo: string;
  mensaje: string;
  accion: string;
  peligro?: boolean;
}

/** Pide un motivo obligatorio para operaciones que quedan auditadas (anulación, salida sin cobro). */
@Component({
  selector: 'app-motivo-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>{{ datos.titulo }}</h2>
    <mat-dialog-content>
      <p>{{ datos.mensaje }}</p>
      <mat-form-field class="ancho-completo">
        <mat-label>Motivo</mat-label>
        <textarea matInput [formControl]="motivo" rows="3" maxlength="300" cdkFocusInitial></textarea>
        <mat-hint align="end">{{ motivo.value.length }}/300 · queda registrado en auditoría</mat-hint>
        <mat-error>Indique el motivo (mínimo 5 caracteres)</mat-error>
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button [class.boton-peligro]="datos.peligro" (click)="confirmar()">{{ datos.accion }}</button>
    </mat-dialog-actions>
  `,
})
export class MotivoDialogo {
  protected readonly datos = inject<DatosMotivo>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<MotivoDialogo, string>);
  protected readonly motivo = new FormControl('', {
    nonNullable: true, validators: [Validators.required, Validators.minLength(5), Validators.maxLength(300)],
  });

  protected confirmar(): void {
    const valor = this.motivo.value.trim();
    if (valor.length < 5) {
      this.motivo.markAsTouched();
      this.motivo.setErrors({ minlength: true });
      return;
    }
    this.ref.close(valor);
  }
}
