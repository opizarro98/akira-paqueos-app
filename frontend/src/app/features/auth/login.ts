import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { mensajeDeError } from '../../core/http/problema';
import { Marca } from './marca';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule,
    MatProgressSpinnerModule, Marca],
  template: `
    <div class="tarjeta">
      <app-marca />
      <h2>Iniciar sesión</h2>
      <p class="ayuda">Ingrese con su usuario o correo electrónico.</p>

      @if (expirada) {
        <div class="alerta info"><mat-icon>schedule</mat-icon>Su sesión expiró. Ingrese nuevamente.</div>
      }
      @if (error()) {
        <div class="alerta error" role="alert"><mat-icon>error</mat-icon>{{ error() }}</div>
      }

      <form [formGroup]="form" (ngSubmit)="ingresar()">
        <mat-form-field>
          <mat-label>Usuario o correo</mat-label>
          <mat-icon matPrefix>person</mat-icon>
          <input matInput formControlName="login" autocomplete="username" autofocus />
          @if (form.controls.login.hasError('required')) {
            <mat-error>Ingrese su usuario</mat-error>
          }
        </mat-form-field>

        <mat-form-field>
          <mat-label>Contraseña</mat-label>
          <mat-icon matPrefix>lock</mat-icon>
          <input matInput formControlName="password" [type]="verPassword() ? 'text' : 'password'"
                 autocomplete="current-password" />
          <button mat-icon-button matSuffix type="button" (click)="verPassword.set(!verPassword())"
                  [attr.aria-label]="verPassword() ? 'Ocultar contraseña' : 'Mostrar contraseña'">
            <mat-icon>{{ verPassword() ? 'visibility_off' : 'visibility' }}</mat-icon>
          </button>
          @if (form.controls.password.hasError('required')) {
            <mat-error>Ingrese su contraseña</mat-error>
          }
        </mat-form-field>

        <button mat-flat-button class="enviar" type="submit" [disabled]="cargando()">
          @if (cargando()) {
            <mat-spinner diameter="20" />
          } @else {
            Ingresar
          }
        </button>
      </form>

      <div class="enlaces">
        <a routerLink="/olvide-password">¿Olvidó su contraseña?</a>
      </div>
    </div>
  `,
  styleUrl: './auth-layout.scss',
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly form = inject(NonNullableFormBuilder).group({
    login: ['', Validators.required],
    password: ['', Validators.required],
  });
  protected readonly cargando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly verPassword = signal(false);
  protected readonly expirada = this.route.snapshot.queryParamMap.has('expirada');

  protected ingresar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.cargando.set(true);
    this.error.set(null);
    const { login, password } = this.form.getRawValue();
    this.auth.login(login, password).subscribe({
      next: (usuario) => {
        const destino = usuario.debeCambiarPassword
          ? '/cambiar-password'
          : (this.route.snapshot.queryParamMap.get('returnUrl') ?? '/');
        this.router.navigateByUrl(destino);
      },
      error: (e: HttpErrorResponse) => {
        this.cargando.set(false);
        this.error.set(mensajeDeError(e));
        this.form.controls.password.reset();
      },
    });
  }
}
