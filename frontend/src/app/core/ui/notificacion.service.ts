import { inject, Injectable } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';

@Injectable({ providedIn: 'root' })
export class NotificacionService {
  private readonly snack = inject(MatSnackBar);

  exito(mensaje: string): void {
    this.snack.open(mensaje, 'Cerrar', { duration: 3500, panelClass: 'toast-exito' });
  }

  error(mensaje: string): void {
    this.snack.open(mensaje, 'Cerrar', { duration: 6000, panelClass: 'toast-error' });
  }

  info(mensaje: string): void {
    this.snack.open(mensaje, 'Cerrar', { duration: 3500 });
  }
}
