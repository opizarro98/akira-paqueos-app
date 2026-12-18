import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { mensajeDeError } from '../../core/http/problema';
import { coinciden, MENSAJE_PASSWORD, PATRON_PASSWORD } from '../../shared/validadores';
import { Marca } from './marca';

@Component({
  selector: 'app-restablecer-password',
  imports: [ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, Marca],
  template: `
    <div class="tarjeta">
      <app-marca />
      <h2>Nueva contraseña</h2>
      @if (!token) {
        <div class="alerta error"><mat-icon>link_off</mat-icon>El enlace no es válido.</div>
      } @else if (listo()) {
        <div class="alerta exito"><mat-icon>check_circle</mat-icon>Su contraseña fue actualizada.</div>
        <a mat-flat-button class="enviar" routerLink="/login">Iniciar sesión</a>
      } @else {
        <p class="ayuda">{{ mensajePassword }}.</p>
        @if (error()) {
          <div class="alerta error"><mat-icon>error</mat-icon>{{ error() }}</div>
        }
        <form [formGroup]="form" (ngSubmit)="guardar()">
          <mat-form-field>
            <mat-label>Nueva contraseña</mat-label>
            <input matInput type="password" formControlName="password" autocomplete="new-password" />
            @if (form.controls.password.invalid) {
              <mat-error>{{ mensajePassword }}</mat-error>
            }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Confirmar contraseña</mat-label>
            <input matInput type="password" formControlName="confirmacion" autocomplete="new-password" />
          </mat-form-field>
          @if (form.hasError('noCoinciden') && form.controls.confirmacion.touched) {
            <div class="alerta error">Las contraseñas no coinciden</div>
          }
          <button mat-flat-button class="enviar" type="submit" [disabled]="cargando()">Guardar contraseña</button>
        </form>
      }
      <div class="enlaces"><a routerLink="/login">Volver al inicio de sesión</a></div>
    </div>
  `,
  styleUrl: './auth-layout.scss',
})
export class RestablecerPassword {
  private readonly auth = inject(AuthService);
  protected readonly token = inject(ActivatedRoute).snapshot.queryParamMap.get('token');
  protected readonly mensajePassword = MENSAJE_PASSWORD;
  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      password: ['', [Validators.required, Validators.pattern(PATRON_PASSWORD)]],
      confirmacion: ['', Validators.required],
    },
    { validators: coinciden('password', 'confirmacion') },
  );
  protected readonly cargando = signal(false);
  protected readonly listo = signal(false);
  protected readonly error = signal<string | null>(null);

  protected guardar(): void {
    if (this.form.invalid || !this.token) {
      this.form.markAllAsTouched();
      return;
    }
    this.cargando.set(true);
    this.auth.restablecerPassword(this.token, this.form.getRawValue().password).subscribe({
      next: () => this.listo.set(true),
      error: (e) => {
        this.cargando.set(false);
        this.error.set(mensajeDeError(e));
      },
    });
  }
}
