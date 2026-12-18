import { Component, computed, inject, input, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTabsModule } from '@angular/material/tabs';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Empresa, EmpresasApi } from '../../../core/api/empresas.api';
import { ConfiguracionParqueadero, Parqueadero, ParqueaderosApi } from '../../../core/api/parqueaderos.api';
import { AuthService } from '../../../core/auth/auth.service';
import { aplicarErroresServidor } from '../../../core/http/problema';
import { ConfirmacionService } from '../../../core/ui/confirmacion.service';
import { NotificacionService } from '../../../core/ui/notificacion.service';
import { EncabezadoPagina } from '../../../shared/encabezado-pagina/encabezado-pagina';
import { EstadoChip } from '../../../shared/estado-chip/estado-chip';
import { EspaciosParqueadero } from './espacios-parqueadero';

@Component({
  selector: 'app-parqueadero-detalle',
  imports: [ReactiveFormsModule, RouterLink, MatTabsModule, MatCardModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatButtonModule, MatIconModule, MatSlideToggleModule, MatCheckboxModule, EncabezadoPagina,
    EstadoChip, EspaciosParqueadero],
  templateUrl: './parqueadero-detalle.html',
  styles: `
    mat-card { padding: 8px 8px 16px; margin-top: 16px; }
    .seccion { font: var(--mat-sys-title-small); margin: 16px 0 8px; color: var(--mat-sys-on-surface-variant); }
    .toggles { display: flex; flex-wrap: wrap; gap: 8px 24px; margin: 8px 0 16px; }
  `,
})
export class ParqueaderoDetalle implements OnInit {
  /** Parámetro de ruta (withComponentInputBinding). Ausente en "nuevo". */
  readonly id = input<string>();

  private readonly api = inject(ParqueaderosApi);
  private readonly empresasApi = inject(EmpresasApi);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);
  private readonly confirmacion = inject(ConfirmacionService);
  private readonly notificacion = inject(NotificacionService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly esNuevo = computed(() => !this.id());
  protected readonly parqueadero = signal<Parqueadero | null>(null);
  protected readonly empresas = signal<Empresa[]>([]);
  protected readonly guardando = signal(false);
  protected readonly esSuperAdmin = computed(() => this.auth.usuario()?.superAdmin ?? false);

  protected readonly zonas = ['America/Guayaquil', 'America/Bogota', 'America/Lima', 'America/Mexico_City',
    'America/Santiago', 'America/Argentina/Buenos_Aires', 'America/New_York', 'Europe/Madrid', 'UTC'];

  protected readonly datos = this.fb.group({
    empresaId: [0, Validators.min(1)],
    codigo: ['', [Validators.required, Validators.pattern(/^[A-Z0-9_-]{1,20}$/)]],
    nombreComercial: ['', [Validators.required, Validators.maxLength(200)]],
    ruc: [''],
    direccion: ['', Validators.required],
    telefono: [''],
    email: ['', Validators.email],
    logoUrl: [''],
    zonaHoraria: ['America/Guayaquil'],
    capacidadTotal: [50, [Validators.required, Validators.min(1), Validators.max(100000)]],
  });

  protected readonly config = this.fb.group({
    abierto24h: [true],
    horaApertura: [''],
    horaCierre: [''],
    toleranciaSalidaMin: [10, [Validators.required, Validators.min(0), Validators.max(240)]],
    prefijoTicket: ['T', [Validators.required, Validators.pattern(/^[A-Z0-9-]{1,10}$/)]],
    prefijoComprobante: ['C', [Validators.required, Validators.pattern(/^[A-Z0-9-]{1,10}$/)]],
    moneda: ['USD', [Validators.required, Validators.pattern(/^[A-Z]{3}$/)]],
    ticketAnchoMm: [80],
    ticketMostrarLogo: [true],
    ticketMostrarQr: [true],
    ticketMostrarBarras: [false],
    ticketMensaje: [''],
    ticketPie: [''],
  });

  ngOnInit(): void {
    this.empresasApi.listar().subscribe((e) => this.empresas.set(e.filter((x) => x.activo)));
    const id = Number(this.id());
    if (id) {
      forkJoin([this.api.obtener(id), this.api.configuracion(id)]).subscribe(([p, c]) => {
        this.parqueadero.set(p);
        this.datos.patchValue({ ...p, ruc: p.ruc ?? '', telefono: p.telefono ?? '', email: p.email ?? '',
          logoUrl: p.logoUrl ?? '' });
        this.datos.controls.empresaId.disable();
        this.config.patchValue({ ...c, horaApertura: c.horaApertura?.slice(0, 5) ?? '',
          horaCierre: c.horaCierre?.slice(0, 5) ?? '', ticketMensaje: c.ticketMensaje ?? '', ticketPie: c.ticketPie ?? '' });
      });
    }
  }

  protected guardarDatos(): void {
    if (this.datos.invalid) {
      this.datos.markAllAsTouched();
      return;
    }
    const v = this.datos.getRawValue();
    const req = { ...v, ruc: v.ruc || null, telefono: v.telefono || null, email: v.email || null,
      logoUrl: v.logoUrl || null, zonaHoraria: v.zonaHoraria || null };
    this.guardando.set(true);
    const p = this.parqueadero();
    (p ? this.api.actualizar(p.id, req) : this.api.crear(req)).subscribe({
      next: (r) => {
        this.guardando.set(false);
        this.notificacion.exito(p ? 'Parqueadero actualizado' : 'Parqueadero creado');
        this.auth.cargarUsuario().subscribe();
        if (p) {
          this.parqueadero.set(r);
        } else {
          this.router.navigate(['/admin/parqueaderos', r.id]);
        }
      },
      error: (e) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.datos, e);
      },
    });
  }

  protected guardarConfiguracion(): void {
    const p = this.parqueadero();
    const v = this.config.getRawValue();
    if (!v.abierto24h && (!v.horaApertura || !v.horaCierre)) {
      this.notificacion.error('Indique la hora de apertura y cierre, o marque abierto 24 horas');
      return;
    }
    if (!p || this.config.invalid) {
      this.config.markAllAsTouched();
      return;
    }
    const req: ConfiguracionParqueadero = {
      ...v,
      horaApertura: v.abierto24h ? null : v.horaApertura,
      horaCierre: v.abierto24h ? null : v.horaCierre,
      ticketMensaje: v.ticketMensaje || null,
      ticketPie: v.ticketPie || null,
    };
    this.guardando.set(true);
    this.api.guardarConfiguracion(p.id, req).subscribe({
      next: () => {
        this.guardando.set(false);
        this.notificacion.exito('Configuración guardada');
      },
      error: (e) => {
        this.guardando.set(false);
        aplicarErroresServidor(this.config, e);
      },
    });
  }

  protected cambiarEstado(): void {
    const p = this.parqueadero();
    if (!p) {
      return;
    }
    this.confirmacion.confirmar({
      titulo: p.activo ? 'Desactivar parqueadero' : 'Activar parqueadero',
      mensaje: p.activo ? 'Los usuarios dejarán de poder operar en este parqueadero.' : '¿Activar el parqueadero?',
      peligro: p.activo,
    }).subscribe((ok) => {
      if (ok) {
        this.api.cambiarEstado(p.id, !p.activo).subscribe((r) => {
          this.parqueadero.set(r);
          this.auth.cargarUsuario().subscribe();
        });
      }
    });
  }
}
