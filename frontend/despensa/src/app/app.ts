import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Avisos } from './core/layout/avisos/avisos';
import { TemaService } from './core/services/tema.service';

@Component({
  imports: [Avisos, RouterOutlet],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  // Se inyecta aquí para que el tema elegido se aplique en todas las pantallas, también en login y registro.
  private readonly tema = inject(TemaService);
}
