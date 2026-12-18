import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-sin-acceso',
  imports: [MatButtonModule, MatIconModule, RouterLink],
  template: `
    <div class="centro">
      <mat-icon class="icono">lock</mat-icon>
      <h1>Sin acceso</h1>
      <p>No tiene permisos para ver esta sección en el parqueadero seleccionado.</p>
      <a mat-flat-button routerLink="/">Ir al inicio</a>
    </div>
  `,
  styles: `
    .centro { text-align: center; padding: 64px 16px; }
    .icono { font-size: 64px; width: 64px; height: 64px; color: var(--mat-sys-outline); }
    p { color: var(--mat-sys-on-surface-variant); }
  `,
})
export class SinAcceso {}
