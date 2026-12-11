import { HttpErrorResponse } from '@angular/common/http';
import {
  afterNextRender,
  Component,
  computed,
  ElementRef,
  inject,
  Injector,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, map, Observable, of, Subject, switchMap, timer } from 'rxjs';
import {
  ProductoRequest,
  ProductoResponse,
  SugerenciaProducto,
  UnidadMedida,
} from '../../../../core/models/producto';
import { ProductosService } from '../../../../core/services/productos.service';
import { normalizarBusqueda, PartesResaltadas, resaltarCoincidencia } from './resaltar-coincidencia';

/** Mismos límites que la API: así el error se ve antes de enviar. */
const MAX_NOMBRE = 100;
const MAX_CANTIDAD = 9999;

/** Se espera a que el usuario deje de teclear este tiempo antes de pedir sugerencias. */
export const ESPERA_SUGERENCIAS_MS = 300;
/** Letras mínimas (sin contar espacios) para empezar a sugerir, igual que la API. */
export const MIN_LETRAS_SUGERENCIAS = 2;

/** Sugerencia lista para pintar, con el trozo que coincide con lo escrito ya separado. */
interface SugerenciaVisible extends SugerenciaProducto {
  partes: PartesResaltadas;
}

/** Unidades en el orden del desplegable, con el texto que ve el usuario. */
const OPCIONES_UNIDAD: { valor: UnidadMedida; texto: string }[] = [
  { valor: 'UNIDADES', texto: 'Unidades' },
  { valor: 'KG', texto: 'kg' },
  { valor: 'G', texto: 'g' },
  { valor: 'L', texto: 'L' },
  { valor: 'ML', texto: 'ml' },
  { valor: 'PAQUETES', texto: 'Paquetes' },
];

type Campo = 'nombre' | 'cantidad' | 'unidad' | 'nota';

/**
 * Formulario para apuntar un producto en una lista. Pensado para ir rápido en el móvil: basta con
 * escribir el nombre y pulsar Enter; cantidad, unidad y nota quedan en "Más detalles".
 * Tras añadir, el formulario se vacía y el foco vuelve al nombre para seguir apuntando.
 *
 * Mientras se escribe el nombre se proponen productos (patrón combobox de ARIA): primero lo que el grupo
 * ya ha apuntado antes y después productos comunes. Se eligen con el dedo, el ratón o las flechas + Enter,
 * y Escape las cierra. Elegir una solo rellena el nombre: luego se pueden poner detalles antes de añadir.
 */
@Component({
  selector: 'app-anadir-producto',
  styleUrl: './anadir-producto.css',
  templateUrl: './anadir-producto.html',
})
export class AnadirProducto {
  private readonly productosService = inject(ProductosService);
  private readonly injector = inject(Injector);

  readonly grupoId = input.required<number>();
  readonly listaId = input.required<number>();
  /** Se emite con el producto tal y como lo devuelve la API. */
  readonly anadido = output<ProductoResponse>();
  /** Se emite al empezar a escribir, para que la página quite el último mensaje de éxito. */
  readonly editando = output<void>();

  private readonly nombreInput = viewChild.required<ElementRef<HTMLInputElement>>('nombreInput');
  private readonly cantidadInput = viewChild<ElementRef<HTMLInputElement>>('cantidadInput');

  /** Cada texto escrito en el nombre; null cancela la búsqueda pendiente y cierra las sugerencias. */
  private readonly textoBuscado = new Subject<string | null>();

  protected readonly opcionesUnidad = OPCIONES_UNIDAD;
  protected readonly maxNombre = MAX_NOMBRE;

  protected readonly nombre = signal('');
  protected readonly cantidad = signal('');
  protected readonly unidad = signal<UnidadMedida>('UNIDADES');
  protected readonly nota = signal('');
  protected readonly detallesAbiertos = signal(false);
  protected readonly isSaving = signal(false);
  protected readonly nombreError = signal('');
  protected readonly cantidadError = signal('');
  protected readonly saveError = signal('');
  protected readonly sugerencias = signal<SugerenciaVisible[]>([]);
  /** Posición de la sugerencia marcada con las flechas, o -1 si no hay ninguna. */
  protected readonly sugerenciaActiva = signal(-1);
  protected readonly sugerenciasAbiertas = computed(() => this.sugerencias().length > 0);
  protected readonly idSugerenciaActiva = computed(() =>
    this.sugerenciaActiva() >= 0 ? `producto-sugerencia-${this.sugerenciaActiva()}` : null,
  );

  /** Lo que oye quien usa lector de pantalla al llegar sugerencias. */
  protected readonly avisoSugerencias = computed(() => {
    const total = this.sugerencias().length;
    if (!total) {
      return '';
    }
    return total === 1 ? '1 sugerencia. Usa las flechas para elegirla.' : `${total} sugerencias. Usa las flechas para elegir.`;
  });

  constructor() {
    // switchMap + timer hace de debounce y además descarta la respuesta de una búsqueda ya superada.
    this.textoBuscado
      .pipe(
        switchMap((texto) => (texto === null ? of([]) : timer(ESPERA_SUGERENCIAS_MS).pipe(switchMap(() => this.buscar(texto))))),
        takeUntilDestroyed(),
      )
      .subscribe((sugerencias) => {
        this.sugerencias.set(sugerencias);
        this.sugerenciaActiva.set(-1);
      });
  }

  /** Resumen de los detalles puestos, para verlos aunque el panel esté cerrado. */
  protected readonly resumenDetalles = computed(() => {
    const partes: string[] = [];
    if (this.cantidad().trim()) {
      const unidad = OPCIONES_UNIDAD.find((opcion) => opcion.valor === this.unidad())?.texto ?? '';
      partes.push(`${this.cantidad().trim()} ${unidad.toLowerCase()}`);
    }
    if (this.nota().trim()) {
      partes.push('con nota');
    }
    return partes.join(', ');
  });

  protected alEscribir(campo: Campo, event: Event): void {
    const valor = (event.target as HTMLInputElement | HTMLSelectElement).value;
    if (campo === 'unidad') {
      this.unidad.set(valor as UnidadMedida);
    } else {
      this[campo].set(valor);
    }
    if (campo === 'nombre') {
      this.nombreError.set('');
      this.pedirSugerencias(valor);
    }
    if (campo === 'cantidad') {
      this.cantidadError.set('');
    }
    this.saveError.set('');
    this.editando.emit();
  }

  /** Flechas para moverse por las sugerencias, Enter para elegir la marcada y Escape para cerrarlas. */
  protected alPulsarTeclaEnNombre(event: KeyboardEvent): void {
    const total = this.sugerencias().length;
    if (!total) {
      return;
    }
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        this.sugerenciaActiva.update((activa) => (activa + 1) % total);
        break;
      case 'ArrowUp':
        event.preventDefault();
        this.sugerenciaActiva.update((activa) => (activa <= 0 ? total - 1 : activa - 1));
        break;
      case 'Enter':
        // Sin ninguna marcada, Enter añade lo escrito como siempre.
        if (this.sugerenciaActiva() >= 0) {
          event.preventDefault();
          this.elegirSugerencia(this.sugerencias()[this.sugerenciaActiva()]);
        }
        break;
      case 'Escape':
        event.preventDefault();
        this.cerrarSugerencias();
        break;
    }
  }

  protected elegirSugerencia(sugerencia: SugerenciaProducto): void {
    this.nombre.set(sugerencia.nombre);
    this.nombreError.set('');
    this.saveError.set('');
    this.cerrarSugerencias();
    this.nombreInput().nativeElement.focus();
  }

  /** Al pulsar una sugerencia el campo no debe perder el foco, o se cerrarían antes del clic. */
  protected mantenerFoco(event: MouseEvent): void {
    event.preventDefault();
  }

  protected cerrarSugerencias(): void {
    this.textoBuscado.next(null);
    this.sugerencias.set([]);
    this.sugerenciaActiva.set(-1);
  }

  protected alternarDetalles(): void {
    this.detallesAbiertos.update((abiertos) => !abiertos);
  }

  protected anadir(event: SubmitEvent): void {
    event.preventDefault();
    if (this.isSaving()) {
      return;
    }
    this.cerrarSugerencias();
    const nombre = this.nombre().trim().replace(/\s+/g, ' ');
    const cantidad = this.leerCantidad();
    this.nombreError.set(nombre ? '' : 'Escribe qué hay que comprar.');
    if (!nombre) {
      this.nombreInput().nativeElement.focus();
      return;
    }
    if (cantidad === undefined) {
      this.detallesAbiertos.set(true);
      afterNextRender(() => this.cantidadInput()?.nativeElement.focus(), { injector: this.injector });
      return;
    }

    const request: ProductoRequest = {
      nombre,
      cantidad,
      unidad: cantidad === null ? null : this.unidad(),
      nota: this.nota().trim() || null,
    };
    this.isSaving.set(true);
    this.saveError.set('');
    this.productosService.anadirProducto(this.grupoId(), this.listaId(), request).subscribe({
      next: (producto) => {
        this.isSaving.set(false);
        this.vaciar();
        this.anadido.emit(producto);
        this.enfocarNombre();
      },
      error: (error: HttpErrorResponse) => {
        this.isSaving.set(false);
        if (error.status === 409) {
          this.nombreError.set(`"${nombre}" ya está apuntado y sin comprar.`);
          this.enfocarNombre();
          return;
        }
        this.saveError.set(this.mensajeError(error));
      },
    });
  }

  /** Con poco texto se cierran al momento; si no, se buscan cuando se deja de teclear. */
  private pedirSugerencias(texto: string): void {
    if (normalizarBusqueda(texto).length < MIN_LETRAS_SUGERENCIAS) {
      this.cerrarSugerencias();
      return;
    }
    this.textoBuscado.next(texto);
  }

  /** Si la búsqueda falla no se molesta al usuario: simplemente no hay sugerencias. */
  private buscar(texto: string): Observable<SugerenciaVisible[]> {
    return this.productosService.sugerirProductos(this.grupoId(), this.listaId(), texto.trim()).pipe(
      map((sugerencias) =>
        sugerencias.map((sugerencia) => ({ ...sugerencia, partes: resaltarCoincidencia(sugerencia.nombre, texto) })),
      ),
      catchError(() => of([])),
    );
  }

  /** Tras una petición el campo sigue deshabilitado hasta el siguiente render: se enfoca después. */
  private enfocarNombre(): void {
    afterNextRender(() => this.nombreInput().nativeElement.focus(), { injector: this.injector });
  }

  /** null si no hay cantidad, el número si es válido y undefined (con el error puesto) si no lo es. */
  private leerCantidad(): number | null | undefined {
    const texto = this.cantidad().trim().replace(',', '.');
    if (!texto) {
      this.cantidadError.set('');
      return null;
    }
    const valor = Number(texto);
    let error = '';
    if (!Number.isFinite(valor) || valor <= 0) {
      error = 'La cantidad debe ser un número mayor que cero.';
    } else if (valor > MAX_CANTIDAD) {
      error = `La cantidad no puede ser mayor que ${MAX_CANTIDAD}.`;
    } else if (!/^\d+(\.\d{1,3})?$/.test(texto)) {
      error = 'La cantidad admite como mucho 3 decimales.';
    }
    this.cantidadError.set(error);
    return error ? undefined : valor;
  }

  /** Se queda la unidad elegida y el panel como estaba: al apuntar varias cosas suelen repetirse. */
  private vaciar(): void {
    this.nombre.set('');
    this.cantidad.set('');
    this.nota.set('');
  }

  private mensajeError(error: HttpErrorResponse): string {
    if (error.status === 403) {
      return 'Ya no formas parte de este grupo.';
    }
    if (error.status === 404) {
      return 'Esta lista ya no existe.';
    }
    if (error.status === 400 && typeof error.error?.detail === 'string') {
      return error.error.detail;
    }
    return 'No hemos podido añadir el producto. Inténtalo de nuevo.';
  }
}
