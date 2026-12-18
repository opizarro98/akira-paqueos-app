import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { FormArray, FormGroup, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { Parqueadero, ParqueaderosApi } from '../../../core/api/parqueaderos.api';
import { Rol, RolesApi } from '../../../core/api/roles.api';
import { AsignacionRol, Usuario, UsuariosApi } from '../../../core/api/usuarios.api';
import { AuthService } from '../../../core/auth/auth.service';
import { P } from '../../../core/auth/permisos';
import { aplicarErroresServidor } from '../../../core/http/problema';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';
import { MENSAJE_PASSWORD, PATRON_PASSWORD } from '../../../shared/validadores';
import { PasswordTemporalDialogo } from './password-temporal-dialogo';

type FilaRol = FormGroup<{
  rolId: import('@angular/forms').FormControl<number | null>;
  parqueaderoId: import('@angular/forms').FormControl<number | null>;
}>;

@Component({
  selector: 'app-usuario-detalle',
  imports: [DatePipe, ReactiveFormsModule, RouterLink, MatCardModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatButtonModule, MatIconModule, MatCheckboxModule, MatMenuModule, MatTooltipModule,
    EncabezadoPagina, EstadoChip],
  templateUrl: './usuario-detalle.html',
  styles: `
    mat-card { margin-bottom: 16px; }
    .fila-rol { display: grid; grid-template-columns: 1fr 1fr auto; gap: 12px; align-items: center; }
    @media (max-width: 700px) { .fila-rol { grid-template-columns: 1fr; } }
    .info { display: flex; flex-wrap: wrap; gap: 24px; color: var(--mat-sys-on-surface-variant); margin-top: 8px; }
  `,
})
export class UsuarioDetalle implements OnInit {
  readonly id = input<string>();

  private readonly api = inject(UsuariosApi);
  private readonly rolesApi = inject(RolesApi);
  private readonly parqueaderosApi = inject(ParqueaderosApi);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly notificacion = inject(NotificacionService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly usuario = signal<Usuario | null>(null);
  protected readonly roles = signal<Rol[]>([]);
  protected readonly parqueaderos = signal<Parqueadero[]>([]);
  protected readonly guardando = signal(false);
  protected readonly esNuevo = computed(() => !this.id());
  protected readonly puedeGestionar = this.auth.tienePermiso(P.USUARIO_GESTIONAR);
  protected readonly esUnoMismo = computed(() => this.usuario()?.id === this.auth.usuario()?.id);
  protected readonly mensajePassword = MENSAJE_PASSWORD;

  /** Roles que el usuario actual puede asignar (los globales solo un SUPER_ADMIN). */
  protected readonly rolesAsignables = computed(() =>
    this.roles().filter((r) => r.activo && (r.alcance === 'PARQUEADERO' || this.auth.usuario()?.superAdmin)));

  protected readonly datos = this.fb.group({
    username: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,60}$/)]],
    email: ['', [Validators.required, Validators.email]],
    nombres: ['', Validators.required],
    apellidos: ['', Validators.required],
    identificacion: [''],
    telefono: [''],
    password: ['', [Validators.required, Validators.pattern(PATRON_PASSWORD)]],
    debeCambiarPassword: [true],
  });

  protected readonly asignaciones = new FormArray<FilaRol>([]);

  ngOnInit(): void {
    this.rolesApi.listar().subscribe((r) => this.roles.set(r));
    this.parqueaderosApi.listar().subscribe((p) => this.parqueaderos.set(p.filter((x) => x.activo)));
    const id = Number(this.id());
    if (id) {
      this.datos.controls.username.disable();
      this.datos.controls.password.disable();
      this.datos.controls.debeCambiarPassword.disable();
      this.cargar(id);
    } else {
      this.agregarRol();
    }
    if (!this.puedeGestionar) {
      this.datos.disable();
      this.asignaciones.disable();
    }
  }

  protected esGlobal(rolId: number | null): boolean {
    return this.roles().find((r) => r.id === rolId)?.alcance === 'GLOBAL';
  }

  protected agregarRol(): void {
    this.asignaciones.push(this.fb.group({
      rolId: this.fb.control<number | null>(null, Validators.required),
      parqueaderoId: this.fb.control<number | null>(this.auth.parqueaderoId()),
    }));
  }

  protected quitarRol(i: number): void {
    this.asignaciones.removeAt(i);
  }

  protected guardar(): void {
    const asignaciones = this.leerAsignaciones();
    if (this.datos.invalid || asignaciones === null) {
      this.datos.markAllAsTouched();
      this.asignaciones.markAllAsTouched();
      return;
    }
    const v = this.datos.getRawValue();
    const u = this.usuario();
    this.guardando.set(true);
    const fin = { error: (e: unknown) => {
      this.guardando.set(false);
      aplicarErroresServidor(this.datos, e);
    } };
    if (!u) {
      this.api.crear({ ...v, identificacion: v.identificacion || null, telefono: v.telefono || null, roles: asignaciones })
        .subscribe({ ...fin, next: (r) => {
          this.notificacion.exito('Usuario creado');
          this.router.navigate(['/admin/usuarios', r.id]);
        } });
      return;
    }
    this.api.actualizar(u.id, { email: v.email, nombres: v.nombres, apellidos: v.apellidos,
      identificacion: v.identificacion || null, telefono: v.telefono || null }).subscribe({ ...fin, next: (r) => {
      this.guardando.set(false);
      this.usuario.set(r);
      this.notificacion.exito('Datos actualizados');
    } });
  }

  protected guardarRoles(): void {
    const u = this.usuario();
    const asignaciones = this.leerAsignaciones();
    if (!u || asignaciones === null) {
      this.asignaciones.markAllAsTouched();
      return;
    }
    this.confirmacion.confirmar({
      titulo: 'Guardar roles',
      mensaje: 'Se cerrarán las sesiones abiertas del usuario para aplicar los nuevos permisos.',
    }).subscribe((ok) => {
      if (ok) {
        this.api.asignarRoles(u.id, asignaciones).subscribe((r) => {
          this.aplicar(r);
          this.notificacion.exito('Roles actualizados');
        });
      }
    });
  }

  protected cambiarEstado(): void {
    const u = this.usuario()!;
    this.confirmacion.confirmar({
      titulo: u.activo ? 'Desactivar usuario' : 'Activar usuario',
      mensaje: u.activo ? 'El usuario no podrá iniciar sesión y se cerrarán sus sesiones.' : '¿Activar el usuario?',
      peligro: u.activo,
    }).subscribe((ok) => ok && this.api.cambiarEstado(u.id, !u.activo).subscribe((r) => this.aplicar(r)));
  }

  protected desbloquear(): void {
    this.api.desbloquear(this.usuario()!.id).subscribe((r) => {
      this.aplicar(r);
      this.notificacion.exito('Usuario desbloqueado');
    });
  }

  protected passwordTemporal(): void {
    const u = this.usuario()!;
    this.dialog.open(PasswordTemporalDialogo, { data: u, width: '420px' }).afterClosed().subscribe((ok) => {
      if (ok) {
        this.notificacion.exito('Contraseña temporal asignada');
        this.cargar(u.id);
      }
    });
  }

  protected cerrarSesiones(): void {
    const u = this.usuario()!;
    this.confirmacion.confirmar({ titulo: 'Cerrar sesiones', mensaje: `¿Cerrar todas las sesiones de ${u.username}?` })
      .subscribe((ok) => ok && this.api.cerrarSesiones(u.id).subscribe(() => this.notificacion.exito('Sesiones cerradas')));
  }

  private cargar(id: number): void {
    this.api.obtener(id).subscribe((u) => this.aplicar(u));
  }

  private aplicar(u: Usuario): void {
    this.usuario.set(u);
    this.datos.patchValue({ ...u, identificacion: u.identificacion ?? '', telefono: u.telefono ?? '' });
    this.asignaciones.clear();
    u.roles.forEach((r) => this.asignaciones.push(this.fb.group({
      rolId: this.fb.control<number | null>(r.rolId, Validators.required),
      parqueaderoId: this.fb.control<number | null>(r.parqueaderoId),
    })));
    if (!this.puedeGestionar) {
      this.asignaciones.disable();
    }
  }

  /** Valida y devuelve las asignaciones; null si hay errores. */
  private leerAsignaciones(): AsignacionRol[] | null {
    const filas = this.asignaciones.getRawValue();
    if (filas.length === 0) {
      this.notificacion.error('Asigne al menos un rol');
      return null;
    }
    const resultado: AsignacionRol[] = [];
    for (const f of filas) {
      if (f.rolId == null) {
        return null;
      }
      const global = this.esGlobal(f.rolId);
      if (!global && f.parqueaderoId == null) {
        this.notificacion.error('Seleccione el parqueadero de cada rol');
        return null;
      }
      resultado.push({ rolId: f.rolId, parqueaderoId: global ? null : f.parqueaderoId });
    }
    return resultado;
  }
}
