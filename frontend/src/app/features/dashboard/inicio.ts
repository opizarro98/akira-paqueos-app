import { DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { Parqueadero, ParqueaderosApi } from '../../core/api/parqueaderos.api';
import { AuthService } from '../../core/auth/auth.service';
import { EncabezadoPagina } from '../../shared/encabezado-pagina/encabezado-pagina';
import { MENU } from '../../layout/menu';

/**
 * Inicio: ocupación del parqueadero seleccionado y accesos rápidos.
 * El dashboard completo con indicadores financieros y gráficos llega en la Fase 6.
 */
@Component({
  selector: 'app-inicio',
  imports: [DecimalPipe, RouterLink, MatCardModule, MatIconModule, MatProgressBarModule, EncabezadoPagina],
  templateUrl: './inicio.html',
  styleUrl: './inicio.scss',
})
export class Inicio {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ParqueaderosApi);

  protected readonly parqueadero = signal<Parqueadero | null>(null);
  protected readonly ocupacion = computed(() => {
    const p = this.parqueadero();
    return p && p.capacidadTotal > 0 ? (p.espaciosOcupados / p.capacidadTotal) * 100 : 0;
  });

  protected readonly accesos = computed(() => {
    this.auth.permisos();
    return MENU.flatMap((g) => g.items)
      .filter((i) => i.ruta !== '/dashboard' && this.auth.tienePermiso(...i.permisos))
      .slice(0, 8);
  });

  protected readonly saludo = (() => {
    const h = new Date().getHours();
    return h < 12 ? 'Buenos días' : h < 19 ? 'Buenas tardes' : 'Buenas noches';
  })();

  constructor() {
    effect(() => {
      const id = this.auth.parqueaderoId();
      this.parqueadero.set(null);
      if (id != null) {
        this.api.obtener(id).subscribe((p) => this.parqueadero.set(p));
      }
    });
  }
}
