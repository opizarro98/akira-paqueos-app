import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { mensajeDeError } from '../../core/http/problema';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { coinciden, MENSAJE_PASSWORD, PATRON_PASSWORD } from '../../shared/validadores';
import { Marca } from './marca';

@Component({
  selector: 'app-cambiar-password',
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, Marca],
  template: `
    <div class="tarjeta">
      <app-marca />
      <h2>Cambiar contraseña</h2>
      @if (obligatorio) {
        <div class="alerta info"><mat-icon>info</mat-icon>Debe definir una nueva contraseña para continuar.</div>
      }
      <p class="ayuda">{{ mensajePassword }}. Se cerrarán sus otras sesiones abiertas.</p>
      @if (error()) {
        <div class="alerta error"><mat-icon>error</mat-icon>{{ error() }}</div>
      }
      <form [formGroup]="form" (ngSubmit)="guardar()">
        <mat-form-field>
          <mat-label>Contraseña actual</mat-label>
          <input matInput type="password" formControlName="actual" autocomplete="current-password" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Nueva contraseña</mat-label>
          <input matInput type="password" formControlName="nueva" autocomplete="new-password" />
          @if (form.controls.nueva.invalid) {
            <mat-error>{{ mensajePassword }}</mat-error>
          }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Confirmar nueva contraseña</mat-label>
          <input matInput type="password" formControlName="confirmacion" autocomplete="new-password" />
        </mat-form-field>
        @if (form.hasError('noCoinciden') && form.controls.confirmacion.touched) {
          <div class="alerta error">Las contraseñas no coinciden</div>
        }
        <button mat-flat-button class="enviar" type="submit" [disabled]="cargando()">Guardar</button>
        <button mat-button type="button" (click)="cancelar()">{{ obligatorio ? 'Cerrar sesión' : 'Cancelar' }}</button>
      </form>
    </div>
  `,
  styleUrl: './auth-layout.scss',
})
export class CambiarPassword {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notificacion = inject(NotificacionService);
  protected readonly obligatorio = this.auth.usuario()?.debeCambiarPassword ?? false;
  protected readonly mensajePassword = MENSAJE_PASSWORD;
  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      actual: ['', Validators.required],
      nueva: ['', [Validators.required, Validators.pattern(PATRON_PASSWORD)]],
      confirmacion: ['', Validators.required],
    },
    { validators: coinciden('nueva', 'confirmacion') },
  );
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.cargando.set(true);
    this.error.set(null);
    const { actual, nueva } = this.form.getRawValue();
    this.auth.cambiarPassword(actual, nueva).subscribe({
      next: () => {
        this.notificacion.exito('Contraseña actualizada');
        this.router.navigateByUrl('/');
      },
      error: (e) => {
        this.cargando.set(false);
        this.error.set(mensajeDeError(e));
      },
    });
  }

  protected cancelar(): void {
    if (this.obligatorio) {
      this.auth.logout();
    } else {
      this.router.navigateByUrl('/');
    }
  }
}
