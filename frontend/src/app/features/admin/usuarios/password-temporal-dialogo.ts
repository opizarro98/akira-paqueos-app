import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Usuario, UsuariosApi } from '../../../core/api/usuarios.api';
import { MENSAJE_PASSWORD, PATRON_PASSWORD } from '../../../shared/validadores';

@Component({
  selector: 'app-password-temporal-dialogo',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  template: `
    <h2 mat-dialog-title>Contraseña temporal</h2>
    <mat-dialog-content>
      <p>{{ usuario.nombres }} deberá cambiarla en su próximo ingreso. Sus sesiones actuales se cerrarán.</p>
      <mat-form-field style="width: 100%">
        <mat-label>Nueva contraseña</mat-label>
        <input matInput [formControl]="password" autocomplete="new-password" />
        <mat-error>{{ mensaje }}</mat-error>
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button (click)="guardar()" [disabled]="guardando()">Asignar</button>
    </mat-dialog-actions>
  `,
})
export class PasswordTemporalDialogo {
  private readonly api = inject(UsuariosApi);
  private readonly ref = inject(MatDialogRef<PasswordTemporalDialogo, boolean>);
  protected readonly usuario = inject<Usuario>(MAT_DIALOG_DATA);
  protected readonly mensaje = MENSAJE_PASSWORD;
  protected readonly guardando = signal(false);
  protected readonly password = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.pattern(PATRON_PASSWORD)],
  });

  protected guardar(): void {
    if (this.password.invalid) {
      this.password.markAsTouched();
      return;
    }
    this.guardando.set(true);
    this.api.restablecerPassword(this.usuario.id, this.password.value).subscribe({
      next: () => this.ref.close(true),
      error: () => this.guardando.set(false),
    });
  }
}
