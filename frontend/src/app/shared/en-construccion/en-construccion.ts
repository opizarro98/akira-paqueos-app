import { Component, inject } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { ActivatedRoute } from '@angular/router';
import { EncabezadoPagina } from '../encabezado-pagina/encabezado-pagina';

/** Página para módulos que se implementan en fases posteriores. */
@Component({
  selector: 'app-en-construccion',
  imports: [MatCardModule, MatIconModule, EncabezadoPagina],
  template: `
    <app-encabezado-pagina [titulo]="titulo()" [icono]="icono()" />
    <mat-card appearance="outlined" class="tarjeta">
      <mat-icon class="icono">construction</mat-icon>
      <h2>Módulo en desarrollo</h2>
      <p>Este módulo se habilita en la {{ fase() }} del proyecto.</p>
    </mat-card>
  `,
  styles: `
    .tarjeta { padding: 48px 24px; text-align: center; }
    .icono { font-size: 56px; width: 56px; height: 56px; color: var(--mat-sys-outline); }
    h2 { font: var(--mat-sys-title-large); margin: 16px 0 4px; }
    p { color: var(--mat-sys-on-surface-variant); margin: 0; }
  `,
})
export class EnConstruccion {
  private readonly data = inject(ActivatedRoute).snapshot.data;
  protected readonly titulo = () => (this.data['titulo'] as string) ?? 'Módulo';
  protected readonly icono = () => (this.data['icono'] as string) ?? 'construction';
  protected readonly fase = () => (this.data['fase'] as string) ?? 'próxima fase';
}
