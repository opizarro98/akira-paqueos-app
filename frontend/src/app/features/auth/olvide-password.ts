import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { mensajeDeError } from '../../core/http/problema';
import { Marca } from './marca';

@Component({
  selector: 'app-olvide-password',
  imports: [ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, Marca],
  template: `
    <div class="tarjeta">
      <app-marca />
      <h2>Recuperar contraseña</h2>
      @if (enviado()) {
        <div class="alerta exito"><mat-icon>mark_email_read</mat-icon>
          Si el correo está registrado, recibirá un enlace para restablecer su contraseña.</div>
      } @else {
        <p class="ayuda">Ingrese el correo asociado a su cuenta y le enviaremos un enlace.</p>
        @if (error()) {
          <div class="alerta error"><mat-icon>error</mat-icon>{{ error() }}</div>
        }
        <form [formGroup]="form" (ngSubmit)="enviar()">
          <mat-form-field>
            <mat-label>Correo electrónico</mat-label>
            <mat-icon matPrefix>mail</mat-icon>
            <input matInput type="email" formControlName="email" autocomplete="email" />
            @if (form.controls.email.invalid) {
              <mat-error>Ingrese un correo válido</mat-error>
            }
          </mat-form-field>
          <button mat-flat-button class="enviar" type="submit" [disabled]="cargando()">Enviar enlace</button>
        </form>
      }
      <div class="enlaces"><a routerLink="/login">Volver al inicio de sesión</a></div>
    </div>
  `,
  styleUrl: './auth-layout.scss',
})
export class OlvidePassword {
  private readonly auth = inject(AuthService);
  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
  });
  protected readonly cargando = signal(false);
  protected readonly enviado = signal(false);
  protected readonly error = signal<string | null>(null);

  protected enviar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.cargando.set(true);
    this.auth.solicitarRecuperacion(this.form.getRawValue().email).subscribe({
      next: () => this.enviado.set(true),
      error: (e) => {
        this.cargando.set(false);
        this.error.set(mensajeDeError(e));
      },
    });
  }
}
