import { Component, computed, effect, inject, signal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { forkJoin } from 'rxjs';
import { CatalogosApi, Parametro } from '../../../core/api/catalogos.api';
import { AuthService } from '../../../core/auth/auth.service';
import { P } from '../../../core/auth/permisos';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';

/** Fila combinada: valor global y, si existe, el propio del parqueadero actual. */
interface FilaParametro {
  global: Parametro;
  local: Parametro | null;
}

@Component({
  selector: 'app-parametros',
  imports: [FormsModule, NgTemplateOutlet, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule, MatIconModule,
    MatTooltipModule, EncabezadoPagina, EstadoChip],
  template: `
    <app-encabezado-pagina titulo="Parámetros" icono="tune"
                           subtitulo="Valores globales y su personalización para el parqueadero actual" />
    <div class="lista">
      @for (f of filas(); track f.global.clave) {
        <div class="tarjeta-tabla parametro">
          <div class="info">
            <span class="monoespaciado clave">{{ f.global.clave }}</span>
            <span class="texto-secundario">{{ f.global.descripcion }}</span>
            <div class="chips">
              <app-estado-chip [texto]="f.global.tipoDato" />
              @if (!f.global.editable) { <app-estado-chip texto="No editable" tono="alerta" /> }
            </div>
          </div>
          <div class="valores">
            <div class="valor">
              <label class="texto-secundario">Global</label>
              <div class="editor">
                @if (editandoGlobal(f.global)) {
                  <ng-container *ngTemplateOutlet="campo; context: { $implicit: f.global, global: true }" />
                } @else {
                  <span class="actual">{{ mostrar(f.global) }}</span>
                  @if (puedeGlobal() && f.global.editable) {
                    <button mat-icon-button (click)="editar(f.global, true)" matTooltip="Editar valor global">
                      <mat-icon>edit</mat-icon>
                    </button>
                  }
                }
              </div>
            </div>
            <div class="valor">
              <label class="texto-secundario">{{ auth.parqueaderoActual()?.nombre }}</label>
              <div class="editor">
                @if (editandoLocal(f.global.clave)) {
                  <ng-container *ngTemplateOutlet="campo; context: { $implicit: f.local ?? f.global, global: false }" />
                } @else {
                  @if (f.local) {
                    <span class="actual">{{ mostrar(f.local) }}</span>
                  } @else {
                    <span class="texto-secundario">Usa el global</span>
                  }
                  @if (f.global.editable && (f.local?.editable ?? true)) {
                    <button mat-icon-button (click)="editar(f.local ?? f.global, false)"
                            [matTooltip]="f.local ? 'Editar valor del parqueadero' : 'Personalizar para este parqueadero'">
                      <mat-icon>{{ f.local ? 'edit' : 'add' }}</mat-icon>
                    </button>
                  }
                }
              </div>
            </div>
          </div>
        </div>
      } @empty {
        <p class="vacio">No hay parámetros</p>
      }
    </div>

    <ng-template #campo let-p let-global="global">
      @if (p.tipoDato === 'BOOLEAN') {
        <mat-form-field subscriptSizing="dynamic">
          <mat-select [(ngModel)]="borrador">
            <mat-option value="true">Sí</mat-option>
            <mat-option value="false">No</mat-option>
          </mat-select>
        </mat-form-field>
      } @else {
        <mat-form-field subscriptSizing="dynamic">
          <input matInput [(ngModel)]="borrador" (keyup.enter)="guardar(p, global)" (keyup.escape)="cancelar()"
                 [type]="p.tipoDato === 'INTEGER' || p.tipoDato === 'DECIMAL' ? 'number' : 'text'" />
        </mat-form-field>
      }
      <button mat-icon-button (click)="guardar(p, global)" matTooltip="Guardar" [disabled]="guardando()"><mat-icon>check</mat-icon></button>
      <button mat-icon-button (click)="cancelar()" matTooltip="Cancelar"><mat-icon>close</mat-icon></button>
    </ng-template>
  `,
  styles: `
    .lista { display: flex; flex-direction: column; gap: 12px; }
    .parametro { display: flex; flex-wrap: wrap; gap: 16px; padding: 16px; align-items: center; justify-content: space-between; }
    .info { display: flex; flex-direction: column; gap: 4px; min-width: 260px; flex: 1; }
    .clave { font-weight: 600; }
    .chips { display: flex; gap: 6px; margin-top: 4px; }
    .valores { display: flex; gap: 24px; flex-wrap: wrap; }
    .valor { display: flex; flex-direction: column; min-width: 220px; }
    .valor label { font-size: 12px; }
    .editor { display: flex; align-items: center; gap: 4px; min-height: 48px; }
    .actual { font-weight: 500; word-break: break-all; }
  `,
})
export class Parametros {
  protected readonly auth = inject(AuthService);
  private readonly api = inject(CatalogosApi);
  private readonly notificacion = inject(NotificacionService);

  protected readonly filas = signal<FilaParametro[]>([]);
  protected readonly guardando = signal(false);
  protected readonly puedeGlobal = computed(() =>
    this.auth.usuario()?.permisosGlobales.includes(P.CONFIG_GESTIONAR) ?? false);
  /** Parámetro en edición: "G:clave" (global) o "L:clave" (parqueadero). */
  private readonly enEdicion = signal<string | null>(null);
  protected borrador = '';

  constructor() {
    effect(() => {
      const id = this.auth.parqueaderoId();
      if (id != null) {
        this.cargar(id);
      }
    });
  }

  protected editandoGlobal(p: Parametro): boolean {
    return this.enEdicion() === `G:${p.clave}`;
  }

  protected editandoLocal(clave: string): boolean {
    return this.enEdicion() === `L:${clave}`;
  }

  protected editar(p: Parametro, global: boolean): void {
    this.borrador = p.valor;
    this.enEdicion.set(`${global ? 'G' : 'L'}:${p.clave}`);
  }

  protected cancelar(): void {
    this.enEdicion.set(null);
  }

  protected mostrar(p: Parametro): string {
    if (p.tipoDato === 'BOOLEAN') {
      return p.valor === 'true' ? 'Sí' : 'No';
    }
    return p.valor === '' ? '(vacío)' : p.valor;
  }

  protected guardar(p: Parametro, global: boolean): void {
    const valor = String(this.borrador ?? '').trim();
    if ((p.tipoDato === 'INTEGER' && !/^-?\d+$/.test(valor)) || (p.tipoDato === 'DECIMAL' && isNaN(Number(valor)))) {
      this.notificacion.error('Valor numérico inválido');
      return;
    }
    const parqueaderoId = this.auth.parqueaderoId()!;
    this.guardando.set(true);
    this.api.guardarParametro(p.clave, valor, global ? undefined : parqueaderoId).subscribe({
      next: () => {
        this.guardando.set(false);
        this.enEdicion.set(null);
        this.notificacion.exito('Parámetro guardado');
        this.cargar(parqueaderoId);
      },
      error: () => this.guardando.set(false),
    });
  }

  private cargar(parqueaderoId: number): void {
    forkJoin([this.api.parametros(), this.api.parametros(parqueaderoId)]).subscribe(([globales, locales]) => {
      const porClave = new Map(locales.map((l) => [l.clave, l]));
      this.filas.set(globales.map((g) => ({ global: g, local: porClave.get(g.clave) ?? null })));
    });
  }
}
