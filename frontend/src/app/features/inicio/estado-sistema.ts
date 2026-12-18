import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { SystemInfo } from '../../core/models/system-info.model';
import { SystemInfoService } from '../../core/services/system-info.service';

type Estado = 'cargando' | 'ok' | 'error';

/** Pantalla temporal (Fase 1) que verifica la comunicación Angular ↔ Spring Boot. */
@Component({
  selector: 'app-estado-sistema',
  imports: [DatePipe, MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './estado-sistema.html',
  styleUrl: './estado-sistema.scss',
})
export class EstadoSistema implements OnInit {
  private readonly systemInfo = inject(SystemInfoService);

  protected readonly estado = signal<Estado>('cargando');
  protected readonly info = signal<SystemInfo | null>(null);

  ngOnInit(): void {
    this.verificar();
  }

  protected verificar(): void {
    this.estado.set('cargando');
    this.systemInfo.getInfo().subscribe({
      next: (info) => {
        this.info.set(info);
        this.estado.set('ok');
      },
      error: () => this.estado.set('error'),
    });
  }
}
