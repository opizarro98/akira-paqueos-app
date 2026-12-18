import { Component } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-marca',
  imports: [MatIconModule],
  template: `
    <div class="marca">
      <span class="logo"><mat-icon>local_parking</mat-icon></span>
      <div><h1>Akira Parqueos</h1><p>Gestión de parqueaderos</p></div>
    </div>
  `,
  styleUrl: './auth-layout.scss',
  styles: `:host { display: block; min-height: 0; padding: 0; background: none; }`,
})
export class Marca {}
