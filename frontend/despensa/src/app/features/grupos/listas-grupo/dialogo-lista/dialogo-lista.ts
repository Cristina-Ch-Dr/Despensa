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
import { GrupoResponse } from '../../../../core/models/grupo';
import { ListaRequest, ListaResponse, TipoLista } from '../../../../core/models/lista';
import { ListasService } from '../../../../core/services/listas.service';

/** Resultado de guardar el formulario: la lista tal y como la devuelve la API. */
export interface ListaGuardada {
  lista: ListaResponse;
  creada: boolean;
}

/**
 * Diálogo para crear una lista o editarla (nombre, descripción, tipo y fecha del evento).
 * Al editar incluye la opción de borrarla, con confirmación porque se lleva sus productos.
 */
@Component({
  selector: 'app-dialogo-lista',
  styleUrls: ['../../dialogo-grupo.css', '../../confirmar-borrado.css', './dialogo-lista.css'],
  templateUrl: './dialogo-lista.html',
})
export class DialogoLista implements OnInit {
  private readonly listasService = inject(ListasService);
  private readonly injector = inject(Injector);

  readonly grupo = input.required<GrupoResponse>();
  /** Lista a editar; sin ella el diálogo crea una nueva. */
  readonly lista = input<ListaResponse | null>(null);
  /** Se emite tras crear o guardar la lista; el diálogo se cierra a continuación. */
  readonly guardada = output<ListaGuardada>();
  /** Se emite tras borrar la lista; el diálogo se cierra a continuación. */
  readonly borrada = output<ListaResponse>();
  /** Se emite al cerrarse el diálogo, por cualquier motivo. */
  readonly cerrado = output<void>();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly nombreInput = viewChild.required<ElementRef<HTMLInputElement>>('nombreInput');
  private readonly mantenerButton = viewChild<ElementRef<HTMLButtonElement>>('mantenerButton');
  private readonly borrarButton = viewChild<ElementRef<HTMLButtonElement>>('borrarButton');

  protected readonly editando = computed(() => this.lista() !== null);

  protected readonly nombre = signal('');
  protected readonly descripcion = signal('');
  protected readonly tipo = signal<TipoLista>('COMPRA');
  protected readonly fechaEvento = signal('');
  protected readonly isSaving = signal(false);
  protected readonly saveError = signal('');

  protected readonly confirmandoBorrado = signal(false);
  protected readonly isDeleting = signal(false);
  protected readonly deleteError = signal('');

  /** Mientras hay una petición en marcha no se puede cerrar el diálogo. */
  protected readonly ocupado = computed(() => this.isSaving() || this.isDeleting());

  constructor() {
    afterNextRender(() => {
      this.dialog().nativeElement.showModal();
      this.nombreInput().nativeElement.focus();
    });
  }

  ngOnInit(): void {
    const lista = this.lista();
    if (lista) {
      this.nombre.set(lista.nombre);
      this.descripcion.set(lista.descripcion ?? '');
      this.tipo.set(lista.tipo);
      this.fechaEvento.set(lista.fechaEvento ?? '');
    }
  }

  protected alEscribir(campo: 'nombre' | 'descripcion' | 'fechaEvento', event: Event): void {
    const valor = (event.target as HTMLInputElement | HTMLTextAreaElement).value;
    this[campo].set(valor);
    this.saveError.set('');
  }

  protected alElegirTipo(tipo: TipoLista): void {
    this.tipo.set(tipo);
    this.saveError.set('');
  }

  protected guardar(event: SubmitEvent): void {
    event.preventDefault();
    const nombre = this.nombre().trim();
    this.saveError.set('');
    if (!nombre) {
      this.saveError.set('Ponle un nombre a la lista.');
      this.nombreInput().nativeElement.focus();
      return;
    }

    const request: ListaRequest = {
      nombre,
      descripcion: this.descripcion().trim() || null,
      tipo: this.tipo(),
      fechaEvento: this.tipo() === 'EVENTO' ? this.fechaEvento() || null : null,
    };
    const grupoId = this.grupo().grupoId;
    const lista = this.lista();
    const peticion = lista
      ? this.listasService.editarLista(grupoId, lista.listaId, request)
      : this.listasService.crearLista(grupoId, request);

    this.isSaving.set(true);
    peticion.subscribe({
      next: (guardada) => {
        this.isSaving.set(false);
        this.guardada.emit({ lista: guardada, creada: !lista });
        this.cerrar();
      },
      error: (error: HttpErrorResponse) => {
        this.isSaving.set(false);
        this.saveError.set(this.mensajeErrorGuardar(error));
      },
    });
  }

  protected pedirConfirmacionBorrado(): void {
    this.deleteError.set('');
    this.confirmandoBorrado.set(true);
    afterNextRender(() => this.mantenerButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected descartarBorrado(): void {
    this.confirmandoBorrado.set(false);
    this.deleteError.set('');
    afterNextRender(() => this.borrarButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected borrar(): void {
    const lista = this.lista();
    if (!lista) {
      return;
    }
    this.isDeleting.set(true);
    this.deleteError.set('');
    this.listasService.borrarLista(this.grupo().grupoId, lista.listaId).subscribe({
      next: () => this.terminarBorrado(lista),
      error: (error: HttpErrorResponse) => {
        if (error.status === 404) {
          // Alguien la borró a la vez: para la pantalla es lo mismo.
          this.terminarBorrado(lista);
          return;
        }
        this.isDeleting.set(false);
        this.deleteError.set(
          error.status === 403
            ? 'Ya no formas parte de este grupo.'
            : 'No hemos podido borrar la lista. Inténtalo de nuevo más tarde.',
        );
      },
    });
  }

  protected textoProductosABorrar(): string {
    const total = this.lista()?.productosTotales ?? 0;
    if (total === 0) {
      return 'La lista está vacía.';
    }
    return total === 1 ? 'Se borrará también su producto.' : `Se borrarán también sus ${total} productos.`;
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

  private terminarBorrado(lista: ListaResponse): void {
    this.isDeleting.set(false);
    this.borrada.emit(lista);
    this.cerrar();
  }

  private mensajeErrorGuardar(error: HttpErrorResponse): string {
    if (error.status === 409) {
      return 'Ya hay una lista con ese nombre en este grupo. Elige otro.';
    }
    if (error.status === 400) {
      return 'Revisa los datos: el nombre es obligatorio (máx. 50 caracteres) y la descripción admite hasta 255.';
    }
    if (error.status === 404 && this.editando()) {
      return 'Esta lista ya no existe: puede que alguien del grupo la haya borrado.';
    }
    if (error.status === 403 || error.status === 404) {
      return 'Ya no formas parte de este grupo.';
    }
    return 'No hemos podido guardar la lista. Inténtalo de nuevo más tarde.';
  }
}
