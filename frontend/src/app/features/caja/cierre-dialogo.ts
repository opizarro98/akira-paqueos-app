import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { finalize, map, startWith } from 'rxjs';
import { CajaDetalle, CajasApi } from '../../core/api/cajas.api';
import { AutorizacionFlujo } from '../../core/ui/autorizacion.service';
import { centavos, DENOMINACIONES_USD, totalArqueo } from '../../core/ui/dinero';

export interface DatosCierre {
  detalle: CajaDetalle;
  /** El supervisor cierra la caja de otro cajero. */
  ajena: boolean;
}

/**
 * Arqueo y cierre de caja: el cajero cuenta el efectivo (por denominación o el total), el
 * sistema muestra la diferencia con lo esperado y exige explicación y supervisor si hay descuadre.
 */
@Component({
  selector: 'app-cierre-dialogo',
  imports: [CurrencyPipe, ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButtonModule,
    MatButtonToggleModule, MatIconModule],
  templateUrl: './cierre-dialogo.html',
  styleUrl: './cierre-dialogo.scss',
})
export class CierreDialogo {
  protected readonly datos = inject<DatosCierre>(MAT_DIALOG_DATA);
  private readonly api = inject(CajasApi);
  private readonly autorizacion = inject(AutorizacionFlujo);
  private readonly ref = inject(MatDialogRef<CierreDialogo, CajaDetalle>);

  protected readonly denominaciones = DENOMINACIONES_USD;
  protected readonly moneda = this.datos.detalle.encabezado.moneda;
  protected readonly esperado = this.datos.detalle.resumen.saldoEsperado;
  protected readonly tolerada = this.datos.detalle.diferenciaTolerada;
  protected readonly modo = new FormControl<'conteo' | 'total'>('conteo', { nonNullable: true });
  protected readonly conteo = new FormGroup(Object.fromEntries(
    DENOMINACIONES_USD.map((d) => [String(d), new FormControl<number | null>(null, [Validators.min(0)])])));
  protected readonly totalDirecto = new FormControl<number | null>(null, [Validators.min(0)]);
  protected readonly observaciones = new FormControl('', { nonNullable: true });
  protected readonly guardando = signal(false);

  protected readonly modoActual = toSignal(this.modo.valueChanges, { initialValue: this.modo.value });
  private readonly totalConteo = toSignal(this.conteo.valueChanges.pipe(
    startWith(this.conteo.value), map((v) => totalArqueo(v as Record<string, number | null>))), { initialValue: 0 });
  private readonly totalManual = toSignal(this.totalDirecto.valueChanges, { initialValue: null });

  protected readonly contado = computed(() => this.modoActual() === 'conteo'
    ? this.totalConteo() : centavos(this.totalManual() ?? 0));
  protected readonly diferencia = computed(() => centavos(this.contado() - this.esperado));
  protected readonly requiereSupervisor = computed(() => Math.abs(this.diferencia()) > this.tolerada);

  protected subtotal(d: number): number {
    return centavos(d * (this.conteo.controls[String(d)]?.value ?? 0));
  }

  protected cerrar(): void {
    if (this.conteo.invalid || this.totalDirecto.invalid) {
      return;
    }
    if (this.diferencia() !== 0 && !this.observaciones.value.trim()) {
      this.observaciones.setErrors({ required: true });
      this.observaciones.markAsTouched();
      return;
    }
    const detalleArqueo = this.modoActual() === 'conteo'
      ? Object.fromEntries(Object.entries(this.conteo.getRawValue())
        .filter(([, n]) => (n ?? 0) > 0).map(([d, n]) => [d, n as number]))
      : null;
    const req = {
      cajaId: this.datos.ajena ? this.datos.detalle.caja.id : null,
      saldoDeclarado: this.contado(),
      detalleArqueo,
      observaciones: this.observaciones.value.trim() || null,
    };
    this.guardando.set(true);
    this.autorizacion.ejecutar((aut) => this.api.cerrar(req, aut), 'Autorizar descuadre de caja')
      .pipe(finalize(() => this.guardando.set(false)))
      .subscribe({ next: (d) => this.ref.close(d), error: () => undefined });
  }
}
