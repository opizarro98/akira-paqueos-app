import { KeyValuePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { AlcanceRol, PermisoInfo, Rol, RolesApi } from '../../../core/api/roles.api';
import { aplicarErroresServidor } from '../../../core/http/problema';

interface DatosRol {
  rol: Rol | null;
  permisos: PermisoInfo[];
}

@Component({
  selector: 'app-rol-dialogo',
  imports: [KeyValuePipe, ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule,
    MatCheckboxModule, MatButtonModule, MatSlideToggleModule],
  template: `
    <h2 mat-dialog-title>{{ rol ? 'Editar rol' : 'Nuevo rol' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" class="grilla-form" id="formRol" (ngSubmit)="guardar()">
        <mat-form-field>
          <mat-label>Código</mat-label>
          <input matInput formControlName="codigo" placeholder="CAJERO_NOCTURNO" />
          <mat-error>Mayúsculas, números y _</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Nombre</mat-label>
          <input matInput formControlName="nombre" />
          <mat-error>Requerido</mat-error>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Alcance</mat-label>
          <mat-select formControlName="alcance">
            <mat-option value="PARQUEADERO">Por parqueadero</mat-option>
            <mat-option value="GLOBAL">Global</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field class="ancho-completo">
          <mat-label>Descripción</mat-label>
          <input matInput formControlName="descripcion" />
        </mat-form-field>
      </form>

      <h3>Permisos ({{ seleccionados().size }})</h3>
      @for (grupo of porModulo() | keyvalue; track grupo.key) {
        <div class="modulo">
          <mat-checkbox [checked]="todos(grupo.value)" [indeterminate]="algunos(grupo.value)"
                        (change)="alternarModulo(grupo.value, $event.checked)"><strong>{{ grupo.key }}</strong></mat-checkbox>
          <div class="permisos">
            @for (p of grupo.value; track p.codigo) {
              <mat-checkbox [checked]="seleccionados().has(p.codigo)" (change)="alternar(p.codigo, $event.checked)">
                {{ p.nombre }}
              </mat-checkbox>
            }
          </div>
        </div>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancelar</button>
      <button mat-flat-button type="submit" form="formRol" [disabled]="guardando()">Guardar</button>
    </mat-dialog-actions>
  `,
  styles: `
    h3 { font: var(--mat-sys-title-small); margin: 8px 0; }
    .modulo { border-top: 1px solid var(--mat-sys-outline-variant); padding: 8px 0; }
    .permisos { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); padding-left: 32px; }
  `,
})
export class RolDialogo {
  private readonly api = inject(RolesApi);
  private readonly ref = inject(MatDialogRef<RolDialogo, Rol>);
  private readonly datos = inject<DatosRol>(MAT_DIALOG_DATA);
  protected readonly rol = this.datos.rol;
  protected readonly guardando = signal(false);
  protected readonly seleccionados = signal(new Set<string>(this.rol?.permisos ?? []));

  protected readonly porModulo = computed(() => {
    const m: Record<string, PermisoInfo[]> = {};
    this.datos.permisos.forEach((p) => (m[p.modulo] ??= []).push(p));
    return m;
  });

  protected readonly form = inject(NonNullableFormBuilder).group({
    codigo: [this.rol?.codigo ?? '', [Validators.required, Validators.pattern(/^[A-Z][A-Z0-9_]{2,39}$/)]],
    nombre: [this.rol?.nombre ?? '', Validators.required],
    descripcion: [this.rol?.descripcion ?? ''],
    alcance: [(this.rol?.alcance ?? 'PARQUEADERO') as AlcanceRol],
  });

  constructor() {
    if (this.rol?.sistema) {
      this.form.controls.codigo.disable();
      this.form.controls.alcance.disable();
    }
  }

  protected todos(ps: PermisoInfo[]): boolean {
    return ps.every((p) => this.seleccionados().has(p.codigo));
  }

  protected algunos(ps: PermisoInfo[]): boolean {
    const n = ps.filter((p) => this.seleccionados().has(p.codigo)).length;
    return n > 0 && n < ps.length;
  }

  protected alternar(codigo: string, marcado: boolean): void {
    this.seleccionados.update((s) => {
      const n = new Set(s);
      if (marcado) {
        n.add(codigo);
      } else {
        n.delete(codigo);
      }
      return n;
    });
  }

  protected alternarModulo(ps: PermisoInfo[], marcado: boolean): void {
    ps.forEach((p) => this.alternar(p.codigo, marcado));
  }

  protected guardar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const req = { ...v, descripcion: v.descripcion || null, permisos: [...this.seleccionados()] };
    this.guardando.set(true);
    (this.rol ? this.api.actualizar(this.rol.id, req) : this.api.crear(req)).subscribe({
      next: (r) => this.ref.close(r),
      error: (e) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.form, e);
      },
    });
  }
}
