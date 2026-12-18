import { Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

/** Título de página con subtítulo opcional y zona de acciones (contenido proyectado). */
@Component({
  selector: 'app-encabezado-pagina',
  imports: [MatIconModule],
  template: `
    <header class="encabezado">
      <div class="textos">
        <h1>
          @if (icono()) {
            <mat-icon>{{ icono() }}</mat-icon>
          }
          {{ titulo() }}
        </h1>
        @if (subtitulo()) {
          <p>{{ subtitulo() }}</p>
        }
      </div>
      <div class="acciones"><ng-content /></div>
    </header>
  `,
  styles: `
    .encabezado {
      display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between;
      gap: 16px; margin-bottom: 24px;
    }
    h1 {
      display: flex; align-items: center; gap: 10px; margin: 0;
      font: var(--mat-sys-headline-small); font-weight: 600;
    }
    h1 mat-icon { color: var(--mat-sys-primary); }
    p { margin: 4px 0 0; color: var(--mat-sys-on-surface-variant); }
    .acciones { display: flex; gap: 8px; flex-wrap: wrap; }
  `,
})
export class EncabezadoPagina {
  readonly titulo = input.required<string>();
  readonly subtitulo = input<string>();
  readonly icono = input<string>();
}
