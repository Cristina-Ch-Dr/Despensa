import { Component, inject } from '@angular/core';
import { AvisosService } from '../../services/avisos.service';

/**
 * Pinta los avisos tipo "toast" de AvisosService. Va una sola vez, en la raíz de la app.
 * Salen arriba (a la derecha bajo la cabecera en ordenador y tablet, a todo el ancho en móvil)
 * para no tapar nunca la barra de navegación ni la barra flotante de añadir productos.
 */
@Component({
  selector: 'app-avisos',
  styleUrl: './avisos.css',
  templateUrl: './avisos.html',
})
export class Avisos {
  protected readonly avisosService = inject(AvisosService);
  protected readonly avisos = this.avisosService.avisos;
}
