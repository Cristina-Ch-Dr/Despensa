import { HttpErrorResponse } from '@angular/common/http';
import {
  afterNextRender,
  Component,
  computed,
  ElementRef,
  inject,
  Injector,
  input,
  OnInit,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { ProductoRequest, ProductoResponse, UnidadMedida } from '../../../../core/models/producto';
import { ProductosService } from '../../../../core/services/productos.service';
import { leerCantidad, MAX_NOMBRE, MAX_NOTA, normalizarNombre, OPCIONES_UNIDAD } from '../datos-producto';

type Campo = 'nombre' | 'cantidad' | 'unidad' | 'nota';

/** Cantidad tal y como se escribe en el campo: con coma decimal, como la lee la gente. */
const FORMATO_CAMPO_CANTIDAD = new Intl.NumberFormat('es', { maximumFractionDigits: 3, useGrouping: false });

/**
 * Diálogo para editar un producto de una lista (nombre, cantidad, unidad y nota) o quitarlo.
 * Quitarlo pide confirmación en el propio diálogo, como al borrar una lista.
 */
@Component({
  selector: 'app-dialogo-producto',
  styleUrls: ['../../dialogo-grupo.css', '../../confirmar-borrado.css', './dialogo-producto.css'],
  templateUrl: './dialogo-producto.html',
})
export class DialogoProducto implements OnInit {
  private readonly productosService = inject(ProductosService);
  private readonly injector = inject(Injector);

  readonly grupoId = input.required<number>();
  readonly listaId = input.required<number>();
  readonly producto = input.required<ProductoResponse>();
  /** Se emite tras guardar los cambios; el diálogo se cierra a continuación. */
  readonly guardado = output<ProductoResponse>();
  /** Se emite tras quitar el producto de la lista; el diálogo se cierra a continuación. */
  readonly quitado = output<ProductoResponse>();
  /** Se emite al cerrarse el diálogo, por cualquier motivo. */
  readonly cerrado = output<void>();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly nombreInput = viewChild.required<ElementRef<HTMLInputElement>>('nombreInput');
  private readonly cantidadInput = viewChild.required<ElementRef<HTMLInputElement>>('cantidadInput');
  private readonly mantenerButton = viewChild<ElementRef<HTMLButtonElement>>('mantenerButton');
  private readonly quitarButton = viewChild<ElementRef<HTMLButtonElement>>('quitarButton');

  protected readonly maxNombre = MAX_NOMBRE;
  protected readonly maxNota = MAX_NOTA;
  protected readonly opcionesUnidad = OPCIONES_UNIDAD;

  protected readonly nombre = signal('');
  protected readonly cantidad = signal('');
  protected readonly unidad = signal<UnidadMedida>('UNIDADES');
  protected readonly nota = signal('');
  protected readonly nombreError = signal('');
  protected readonly cantidadError = signal('');
  protected readonly isSaving = signal(false);
  protected readonly saveError = signal('');

  protected readonly confirmandoQuitar = signal(false);
  protected readonly isRemoving = signal(false);
  protected readonly removeError = signal('');

  /** Mientras hay una petición en marcha no se puede cerrar el diálogo. */
  protected readonly ocupado = computed(() => this.isSaving() || this.isRemoving());

  constructor() {
    afterNextRender(() => {
      this.dialog().nativeElement.showModal();
      this.nombreInput().nativeElement.focus();
    });
  }

  ngOnInit(): void {
    const producto = this.producto();
    this.nombre.set(producto.nombre);
    this.cantidad.set(producto.cantidad === null ? '' : FORMATO_CAMPO_CANTIDAD.format(producto.cantidad));
    this.unidad.set(producto.unidad ?? 'UNIDADES');
    this.nota.set(producto.nota ?? '');
  }

  protected alEscribir(campo: Campo, event: Event): void {
    const valor = (event.target as HTMLInputElement | HTMLSelectElement).value;
    if (campo === 'unidad') {
      this.unidad.set(valor as UnidadMedida);
    } else {
      this[campo].set(valor);
    }
    if (campo === 'nombre') {
      this.nombreError.set('');
    }
    if (campo === 'cantidad') {
      this.cantidadError.set('');
    }
    this.saveError.set('');
  }

  protected guardar(event: SubmitEvent): void {
    event.preventDefault();
    if (this.ocupado()) {
      return;
    }
    const nombre = normalizarNombre(this.nombre());
    const { valor: cantidad, error: cantidadError } = leerCantidad(this.cantidad());
    this.nombreError.set(nombre ? '' : 'Escribe el nombre del producto.');
    this.cantidadError.set(cantidadError);
    this.saveError.set('');
    if (!nombre) {
      this.nombreInput().nativeElement.focus();
      return;
    }
    if (cantidad === undefined) {
      this.cantidadInput().nativeElement.focus();
      return;
    }

    const request: ProductoRequest = {
      nombre,
      cantidad,
      unidad: cantidad === null ? null : this.unidad(),
      nota: this.nota().trim() || null,
    };
    this.isSaving.set(true);
    this.productosService
      .editarProducto(this.grupoId(), this.listaId(), this.producto().productoId, request)
      .subscribe({
        next: (guardado) => {
          this.isSaving.set(false);
          this.guardado.emit(guardado);
          this.cerrar();
        },
        error: (error: HttpErrorResponse) => {
          this.isSaving.set(false);
          if (error.status === 409) {
            this.nombreError.set(`"${nombre}" ya está apuntado y sin comprar.`);
            afterNextRender(() => this.nombreInput().nativeElement.focus(), { injector: this.injector });
            return;
          }
          this.saveError.set(this.mensajeError(error, 'guardar los cambios'));
        },
      });
  }

  protected pedirConfirmacionQuitar(): void {
    this.removeError.set('');
    this.confirmandoQuitar.set(true);
    afterNextRender(() => this.mantenerButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected descartarQuitar(): void {
    this.confirmandoQuitar.set(false);
    this.removeError.set('');
    afterNextRender(() => this.quitarButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected quitar(): void {
    const producto = this.producto();
    this.isRemoving.set(true);
    this.removeError.set('');
    this.productosService.quitarProducto(this.grupoId(), this.listaId(), producto.productoId).subscribe({
      next: () => this.terminarQuitar(producto),
      error: (error: HttpErrorResponse) => {
        if (error.status === 404) {
          // Alguien lo quitó a la vez (o la lista ya no está): para la pantalla es lo mismo.
          this.terminarQuitar(producto);
          return;
        }
        this.isRemoving.set(false);
        this.removeError.set(this.mensajeError(error, 'quitar el producto'));
      },
    });
  }

  protected cerrar(): void {
    this.dialog().nativeElement.close();
  }

  /** Escape cierra el diálogo salvo mientras hay una petición en marcha. */
  protected alCancelar(event: Event): void {
    if (this.ocupado()) {
      event.preventDefault();
    }
  }

  /** Un clic en el fondo (fuera de la caja del diálogo) también lo cierra. */
  protected alPulsarFondo(event: MouseEvent): void {
    if (event.target === this.dialog().nativeElement && !this.ocupado()) {
      this.cerrar();
    }
  }

  private terminarQuitar(producto: ProductoResponse): void {
    this.isRemoving.set(false);
    this.quitado.emit(producto);
    this.cerrar();
  }

  private mensajeError(error: HttpErrorResponse, accion: string): string {
    if (error.status === 403) {
      return 'Ya no formas parte de este grupo.';
    }
    if (error.status === 404) {
      return 'Este producto ya no está en la lista: puede que alguien del grupo lo haya quitado.';
    }
    if (error.status === 400 && typeof error.error?.detail === 'string') {
      return error.error.detail;
    }
    return `No hemos podido ${accion}. Inténtalo de nuevo.`;
  }
}
