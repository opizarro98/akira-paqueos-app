import { Component, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { CajaDetalle, CajasApi } from '../../core/api/cajas.api';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { CajaPanel } from './caja-panel';

/** Detalle de una caja del historial (propia o, para supervisores, de cualquier cajero). */
@Component({
  selector: 'app-caja-detalle',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressBarModule, EncabezadoPagina, CajaPanel],
  template: `
    <app-encabezado-pagina [titulo]="detalle() ? 'Caja ' + detalle()!.caja.numero : 'Caja'" icono="receipt_long">
      <a mat-button routerLink="/caja/historial"><mat-icon>arrow_back</mat-icon>Historial</a>
    </app-encabezado-pagina>
    @if (detalle(); as d) {
      <app-caja-panel [detalle]="d" (cambio)="cargar()" (cerrada)="detalle.set($event)" />
    } @else {
      <mat-progress-bar mode="indeterminate" />
    }
  `,
})
export class CajaDetalleRuta {
  readonly id = input.required<string>();
  private readonly api = inject(CajasApi);
  protected readonly detalle = signal<CajaDetalle | null>(null);

  constructor() {
    effect(() => {
      this.id();
      this.cargar();
    });
  }

  cargar(): void {
    this.api.obtener(Number(this.id())).subscribe((d) => this.detalle.set(d));
  }
}
