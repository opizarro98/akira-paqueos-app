import { inject, Injectable } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { Observable } from 'rxjs';
import { DialogoConfirmacion, DatosConfirmacion } from '../../shared/dialogo-confirmacion/dialogo-confirmacion';

@Injectable({ providedIn: 'root' })
export class ConfirmacionService {
  private readonly dialog = inject(MatDialog);

  confirmar(datos: DatosConfirmacion): Observable<boolean | undefined> {
    return this.dialog.open(DialogoConfirmacion, { data: datos, width: '420px', autoFocus: false }).afterClosed();
  }
}
