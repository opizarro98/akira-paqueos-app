import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSelectModule } from '@angular/material/select';
import { MatSidenav, MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AuthService } from '../core/auth/auth.service';
import { MENU } from './menu';

/** Estructura principal: menú lateral, barra superior con selector de parqueadero y contenido. */
@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet, RouterLink, RouterLinkActive, MatSidenavModule, MatToolbarModule, MatListModule,
    MatIconModule, MatButtonModule, MatMenuModule, MatSelectModule, MatDividerModule, MatTooltipModule,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly sidenav = viewChild.required(MatSidenav);

  protected readonly movil = toSignal(
    inject(BreakpointObserver).observe('(max-width: 959px)').pipe(map((r) => r.matches)),
    { initialValue: false },
  );

  /** Menú filtrado por los permisos del parqueadero seleccionado. */
  protected readonly menu = computed(() => {
    this.auth.permisos();
    return MENU.map((g) => ({ ...g, items: g.items.filter((i) => this.auth.tienePermiso(...i.permisos)) }))
      .filter((g) => g.items.length > 0);
  });

  protected readonly iniciales = computed(() => {
    const u = this.auth.usuario();
    return u ? (u.nombres[0] + (u.apellidos[0] ?? '')).toUpperCase() : '';
  });

  protected readonly rolesActuales = computed(() => {
    const u = this.auth.usuario();
    if (!u) {
      return '';
    }
    const roles = u.rolesGlobales.length ? u.rolesGlobales : (this.auth.parqueaderoActual()?.roles ?? []);
    return roles.map((r) => r.replace('_', ' ').toLowerCase()).join(', ');
  });

  constructor() {
    // En móvil, cerrar el menú al navegar
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd)).subscribe(() => {
      if (this.movil()) {
        this.sidenav().close();
      }
    });
  }

  protected cambiarParqueadero(id: number): void {
    this.auth.seleccionarParqueadero(id);
    // Recarga la vista actual con los datos del nuevo parqueadero
    const url = this.router.url;
    this.router.navigateByUrl('/', { skipLocationChange: true }).then(() => this.router.navigateByUrl(url));
  }

  protected salir(): void {
    this.auth.logout();
  }
}
