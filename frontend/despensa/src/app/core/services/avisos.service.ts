import { Injectable, OnDestroy, signal } from '@angular/core';

/** Un aviso que se está viendo en pantalla. */
export interface Aviso {
  readonly id: number;
  readonly mensaje: string;
}

/** Temporizador de un aviso: lo que le queda en pantalla y cuándo empezó a contar por última vez. */
interface Temporizador {
  restante: number;
  inicio: number;
  timeout: ReturnType<typeof setTimeout> | null;
}

/**
 * Avisos tipo "toast": mensajes cortos que confirman una acción ("Lista anclada", "Producto
 * añadido") y se van solos. Los pinta el componente <app-avisos>, que vive en la raíz de la app
 * para que un aviso siga viéndose aunque se cambie de pantalla.
 *
 * Mientras el ratón o el foco están encima de un aviso, su cuenta atrás se para.
 * Los errores no van aquí: se quedan junto a lo que ha fallado para que no desaparezcan.
 */
@Injectable({ providedIn: 'root' })
export class AvisosService implements OnDestroy {
  /** Tiempo que se ve cada aviso, en milisegundos. */
  static readonly DURACION = 4000;
  /** Avisos que caben a la vez: si llega otro, se va el más antiguo. */
  static readonly MAXIMO = 3;

  private readonly lista = signal<readonly Aviso[]>([]);
  private readonly temporizadores = new Map<number, Temporizador>();
  private siguienteId = 1;

  readonly avisos = this.lista.asReadonly();

  mostrar(mensaje: string): void {
    // Si se repite la misma acción, se renueva el aviso en vez de apilar dos iguales.
    const repetido = this.lista().find((aviso) => aviso.mensaje === mensaje);
    if (repetido) {
      this.cerrar(repetido.id);
    }

    const aviso: Aviso = { id: this.siguienteId++, mensaje };
    const visibles = [...this.lista(), aviso];
    for (const sobrante of visibles.slice(0, Math.max(0, visibles.length - AvisosService.MAXIMO))) {
      this.cerrar(sobrante.id);
    }
    this.lista.update((avisos) => [...avisos, aviso]);
    this.temporizadores.set(aviso.id, {
      restante: AvisosService.DURACION,
      inicio: 0,
      timeout: null,
    });
    this.reanudar(aviso.id);
  }

  cerrar(id: number): void {
    const temporizador = this.temporizadores.get(id);
    if (temporizador?.timeout) {
      clearTimeout(temporizador.timeout);
    }
    this.temporizadores.delete(id);
    this.lista.update((avisos) => avisos.filter((aviso) => aviso.id !== id));
  }

  /** Para la cuenta atrás de un aviso (ratón o foco encima) sin perder el tiempo que le quedaba. */
  pausar(id: number): void {
    const temporizador = this.temporizadores.get(id);
    if (!temporizador?.timeout) {
      return;
    }
    clearTimeout(temporizador.timeout);
    temporizador.timeout = null;
    temporizador.restante -= Date.now() - temporizador.inicio;
  }

  reanudar(id: number): void {
    const temporizador = this.temporizadores.get(id);
    if (!temporizador || temporizador.timeout) {
      return;
    }
    temporizador.inicio = Date.now();
    temporizador.timeout = setTimeout(() => this.cerrar(id), Math.max(temporizador.restante, 0));
  }

  ngOnDestroy(): void {
    for (const temporizador of this.temporizadores.values()) {
      if (temporizador.timeout) {
        clearTimeout(temporizador.timeout);
      }
    }
    this.temporizadores.clear();
  }
}
