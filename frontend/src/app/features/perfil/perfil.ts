import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { SesionActiva } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { ConfirmacionService } from '../../core/ui/confirmacion.service';
import { NotificacionService } from '../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../shared/estado-chip/estado-chip';

@Component({
  selector: 'app-perfil',
  imports: [DatePipe, RouterLink, MatCardModule, MatIconModule, MatButtonModule, MatListModule, MatTooltipModule,
    EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Mi perfil" icono="person">
      <a mat-stroked-button routerLink="/cambiar-password"><mat-icon>key</mat-icon>Cambiar contraseña</a>
    </app-encabezado-pagina>

    @if (auth.usuario(); as u) {
      <div class="columnas">
        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>Datos</mat-card-title></mat-card-header>
          <mat-card-content>
            <dl>
              <dt>Nombre</dt><dd>{{ u.nombres }} {{ u.apellidos }}</dd>
              <dt>Usuario</dt><dd>{{ u.username }}</dd>
              <dt>Correo</dt><dd>{{ u.email }}</dd>
            </dl>
          </mat-card-content>
        </mat-card>

        <mat-card appearance="outlined">
          <mat-card-header><mat-card-title>Accesos</mat-card-title></mat-card-header>
          <mat-card-content>
            @if (u.rolesGlobales.length) {
              <p>Roles globales: @for (r of u.rolesGlobales; track r) { <app-estado-chip [texto]="r" tono="info" /> }</p>
            }
            @for (p of u.parqueaderos; track p.id) {
              <div class="acceso">
                <span>{{ p.nombre }}</span>
                <span>@for (r of p.roles; track r) { <app-estado-chip [texto]="r" tono="neutro" /> }</span>
              </div>
            }
          </mat-card-content>
        </mat-card>
      </div>
    }

    <mat-card appearance="outlined" class="sesiones">
      <mat-card-header><mat-card-title>Sesiones activas</mat-card-title></mat-card-header>
      <mat-list>
        @for (s of sesiones(); track s.id) {
          <mat-list-item>
            <mat-icon matListItemIcon>{{ esMovil(s.userAgent) ? 'smartphone' : 'computer' }}</mat-icon>
            <span matListItemTitle>
              {{ navegador(s.userAgent) }} · {{ s.ip ?? 'IP desconocida' }}
              @if (s.actual) { <app-estado-chip texto="Esta sesión" tono="exito" /> }
            </span>
            <span matListItemLine>Inicio: {{ s.creadoEn | date: 'short' }} · Último uso: {{ s.ultimoUso | date: 'short' }}</span>
            @if (!s.actual) {
              <button matListItemMeta mat-icon-button matTooltip="Cerrar sesión" (click)="cerrar(s)">
                <mat-icon>logout</mat-icon>
              </button>
            }
          </mat-list-item>
        } @empty {
          <div class="vacio">Sin sesiones activas</div>
        }
      </mat-list>
    </mat-card>
  `,
  styles: `
    .columnas { display: grid; gap: 16px; grid-template-columns: repeat(auto-fit, minmax(320px, 1fr)); }
    dl { display: grid; grid-template-columns: 100px 1fr; gap: 8px; margin: 8px 0 0; }
    dt { color: var(--mat-sys-on-surface-variant); }
    dd { margin: 0; }
    .acceso { display: flex; justify-content: space-between; align-items: center; gap: 8px; padding: 8px 0;
      border-bottom: 1px solid var(--mat-sys-outline-variant); }
    .sesiones { margin-top: 16px; }
  `,
})
export class Perfil implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly notificacion = inject(NotificacionService);
  protected readonly sesiones = signal<SesionActiva[]>([]);

  ngOnInit(): void {
    this.cargar();
  }

  protected cerrar(s: SesionActiva): void {
    this.confirmacion
      .confirmar({ titulo: 'Cerrar sesión', mensaje: `¿Cerrar la sesión de ${this.navegador(s.userAgent)}?` })
      .subscribe((ok) => {
        if (ok) {
          this.auth.cerrarSesionRemota(s.id).subscribe(() => {
            this.notificacion.exito('Sesión cerrada');
            this.cargar();
          });
        }
      });
  }

  protected esMovil(ua: string | null): boolean {
    return !!ua && /Mobile|Android|iPhone/i.test(ua);
  }

  protected navegador(ua: string | null): string {
    if (!ua) {
      return 'Dispositivo desconocido';
    }
    const n = /Edg\//.test(ua) ? 'Edge' : /Firefox\//.test(ua) ? 'Firefox' : /Chrome\//.test(ua) ? 'Chrome'
      : /Safari\//.test(ua) ? 'Safari' : 'Navegador';
    const so = /Windows/.test(ua) ? 'Windows' : /Android/.test(ua) ? 'Android' : /iPhone|iPad/.test(ua) ? 'iOS'
      : /Mac OS/.test(ua) ? 'macOS' : /Linux/.test(ua) ? 'Linux' : '';
    return so ? `${n} en ${so}` : n;
  }

  private cargar(): void {
    this.auth.sesiones().subscribe((s) => this.sesiones.set(s));
  }
}
