import { Component, computed, input } from '@angular/core';

export type TonoEstado = 'exito' | 'alerta' | 'peligro' | 'neutro' | 'info';

/** Indicador de estado con color (activo/inactivo, bloqueado, vigente...). */
@Component({
  selector: 'app-estado-chip',
  template: `<span class="chip" [class]="'chip ' + tonoFinal()">{{ texto() }}</span>`,
  styles: `
    .chip {
      display: inline-flex; align-items: center; padding: 2px 10px; border-radius: 999px;
      font: var(--mat-sys-label-medium); white-space: nowrap;
    }
    .exito { background: #e3f5e9; color: #146c2e; }
    .alerta { background: #fff4d6; color: #7a5300; }
    .peligro { background: #fde3e3; color: #a4161a; }
    .info { background: #e2ecff; color: #1d4ed8; }
    .neutro { background: var(--mat-sys-surface-container-high); color: var(--mat-sys-on-surface-variant); }
  `,
})
export class EstadoChip {
  readonly texto = input.required<string>();
  readonly tono = input<TonoEstado>();
  /** Atajo: activo=true -> exito, false -> neutro. */
  readonly activo = input<boolean>();

  protected readonly tonoFinal = computed<TonoEstado>(() => {
    const t = this.tono();
    if (t) {
      return t;
    }
    const a = this.activo();
    return a === undefined ? 'neutro' : a ? 'exito' : 'neutro';
  });
}
