import { HttpErrorResponse } from '@angular/common/http';
import {
  afterNextRender,
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  Injector,
  OnInit,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { GrupoResponse } from '../../../core/models/grupo';
import { ListaResponse } from '../../../core/models/lista';
import { ProductoResponse } from '../../../core/models/producto';
import { UsuarioResumen } from '../../../core/models/usuario';
import { AuthService } from '../../../core/services/auth.service';
import { AvisosService } from '../../../core/services/avisos.service';
import { GruposService } from '../../../core/services/grupos.service';
import { ListasService } from '../../../core/services/listas.service';
import { ProductosService } from '../../../core/services/productos.service';
import {
  eventoPasado,
  plural,
  porcentajeComprado,
  textoCantidad,
  textoFechaEvento,
  textoMomentoCompra,
  textoProductos,
} from '../textos-lista';
import { AnadirProducto } from './anadir-producto/anadir-producto';
import { DialogoProducto } from './dialogo-producto/dialogo-producto';

/** Por qué no se puede ver la lista: el grupo es ajeno, o la lista (o el grupo) no existe. */
type SinAcceso = 'grupo' | 'lista' | null;

/** Lo pendiente, por orden de llegada. */
function porLlegada(a: ProductoResponse, b: ProductoResponse): number {
  return a.fechaCreacion.localeCompare(b.fechaCreacion) || a.productoId - b.productoId;
}

/** Lo comprado, de lo último que se compró a lo primero (como lo ordena la API). */
function porCompraReciente(a: ProductoResponse, b: ProductoResponse): number {
  return (b.fechaCompra ?? '').localeCompare(a.fechaCompra ?? '') || porLlegada(a, b);
}

/** Fecha y hora locales en el mismo formato que manda la API ("2026-12-15T18:40:12.345"), sin zona. */
function ahoraLocal(): string {
  const ahora = new Date();
  return new Date(ahora.getTime() - ahora.getTimezoneOffset() * 60_000).toISOString().slice(0, -1);
}

/**
 * Página de una lista de un grupo: sus productos, separados en lo que queda por comprar y lo
 * comprado, y un formulario para apuntar más. Solo pueden verla los miembros del grupo.
 *
 * Tocar un producto lo marca como comprado (o lo devuelve a lo pendiente). El cambio se ve al momento
 * y, si la API falla, se deshace y se explica junto a la lista. El lápiz abre el diálogo para editarlo
 * o quitarlo, y lo comprado se puede vaciar de una vez.
 */
@Component({
  imports: [RouterLink, AnadirProducto, DialogoProducto],
  selector: 'app-lista-productos',
  styleUrls: ['../listas-comun.css', '../confirmar-borrado.css', './lista-productos.css'],
  templateUrl: './lista-productos.html',
})
export class ListaProductos implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly authService = inject(AuthService);
  private readonly avisos = inject(AvisosService);
  private readonly gruposService = inject(GruposService);
  private readonly listasService = inject(ListasService);
  private readonly productosService = inject(ProductosService);
  private readonly injector = inject(Injector);

  private readonly vaciarButton = viewChild<ElementRef<HTMLButtonElement>>('vaciarButton');
  private readonly mantenerCompradosButton = viewChild<ElementRef<HTMLButtonElement>>('mantenerCompradosButton');
  private readonly confirmarVaciar = viewChild<ElementRef<HTMLElement>>('confirmarVaciar');

  protected readonly textoCantidad = textoCantidad;
  protected readonly grupo = signal<GrupoResponse | null>(null);
  protected readonly lista = signal<ListaResponse | null>(null);
  protected readonly productos = signal<ProductoResponse[]>([]);
  protected readonly isLoading = signal(true);
  protected readonly loadError = signal('');
  protected readonly sinAcceso = signal<SinAcceso>(null);

  protected readonly pendientes = computed(() =>
    this.productos().filter((producto) => !producto.comprado).sort(porLlegada),
  );
  protected readonly comprados = computed(() =>
    this.productos().filter((producto) => producto.comprado).sort(porCompraReciente),
  );

  /** Productos que se están marcando o desmarcando: no se pueden volver a tocar hasta que responda la API. */
  protected readonly cambiando = signal<ReadonlySet<number>>(new Set());
  /** Error al marcar o desmarcar, que se ve encima de la lista. */
  protected readonly accionError = signal('');
  /** Producto abierto en el diálogo de editar. */
  protected readonly editando = signal<ProductoResponse | null>(null);

  protected readonly confirmandoVaciar = signal(false);
  protected readonly isVaciando = signal(false);
  protected readonly vaciarError = signal('');

  protected readonly textoMomentoCompra = textoMomentoCompra;
  protected readonly textoFecha = textoFechaEvento;
  protected readonly eventoPasado = eventoPasado;
  protected readonly textoProductos = textoProductos;
  protected readonly porcentajeComprado = porcentajeComprado;
  protected readonly plural = plural;

  protected grupoId = 0;
  protected listaId = 0;

  ngOnInit(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.grupoId = Number(params.get('grupoId'));
      this.listaId = Number(params.get('listaId'));
      this.cargar();
    });
  }

  protected cargar(): void {
    this.isLoading.set(true);
    this.loadError.set('');
    this.sinAcceso.set(null);
    if (!this.esIdValido(this.grupoId) || !this.esIdValido(this.listaId)) {
      this.mostrarSinAcceso(this.esIdValido(this.grupoId) ? 'lista' : 'grupo');
      return;
    }
    forkJoin({
      grupo: this.gruposService.obtenerGrupo(this.grupoId),
      lista: this.listasService.obtenerLista(this.grupoId, this.listaId),
      productos: this.productosService.listarProductos(this.grupoId, this.listaId),
    }).subscribe({
      next: ({ grupo, lista, productos }) => {
        this.grupo.set(grupo);
        this.lista.set(lista);
        this.productos.set(productos);
        this.isLoading.set(false);
      },
      error: (error: HttpErrorResponse) => {
        if (error.status === 403) {
          this.mostrarSinAcceso('grupo');
          return;
        }
        if (error.status === 404) {
          this.mostrarSinAcceso('lista');
          return;
        }
        this.isLoading.set(false);
        this.loadError.set('No hemos podido cargar la lista. Inténtalo de nuevo.');
      },
    });
  }

  protected productoAnadido(producto: ProductoResponse): void {
    this.productos.update((productos) => [...productos, producto]);
    this.actualizarRecuento();
    this.avisos.mostrar(`"${producto.nombre}" añadido a la lista.`);
  }

  /**
   * Marca o desmarca al momento y lo confirma con la API. No hay aviso: ver el producto pasar de un
   * bloque a otro ya lo confirma, y en el súper se marcan muchos seguidos.
   */
  protected alternarComprado(producto: ProductoResponse): void {
    if (this.cambiando().has(producto.productoId)) {
      return;
    }
    const marcar = !producto.comprado;
    const usuario = this.authService.usuario();
    this.accionError.set('');
    this.marcarCambiando(producto.productoId, true);
    this.reemplazar(
      marcar
        ? {
            ...producto,
            comprado: true,
            compradoPor: usuario ? { usuarioId: usuario.usuarioId, nombre: usuario.nombre } : null,
            fechaCompra: ahoraLocal(),
          }
        : { ...producto, comprado: false, compradoPor: null, fechaCompra: null },
    );

    const peticion = marcar
      ? this.productosService.marcarComprado(this.grupoId, this.listaId, producto.productoId)
      : this.productosService.desmarcarComprado(this.grupoId, this.listaId, producto.productoId);
    peticion.subscribe({
      next: (actualizado) => {
        this.marcarCambiando(producto.productoId, false);
        this.reemplazar(actualizado);
      },
      error: (error: HttpErrorResponse) => {
        this.marcarCambiando(producto.productoId, false);
        if (error.status === 404) {
          this.quitarDeLaPantalla(producto.productoId);
          this.accionError.set(`"${producto.nombre}" ya no está en la lista: alguien del grupo lo ha quitado.`);
          return;
        }
        this.reemplazar(producto);
        this.accionError.set(this.mensajeErrorMarcar(error, producto, marcar));
      },
    });
  }

  protected abrirEdicion(producto: ProductoResponse): void {
    this.accionError.set('');
    this.editando.set(producto);
  }

  protected edicionCerrada(): void {
    const producto = this.editando();
    this.editando.set(null);
    // El foco vuelve al lápiz de ese producto si sigue en la lista; si se quitó, al título.
    afterNextRender(
      () => {
        const lapiz = producto ? document.getElementById(this.idEditar(producto)) : null;
        (lapiz ?? document.getElementById('list-title'))?.focus();
      },
      { injector: this.injector },
    );
  }

  protected productoEditado(producto: ProductoResponse): void {
    this.reemplazar(producto);
    this.avisos.mostrar(`Cambios guardados en "${producto.nombre}".`);
  }

  protected productoQuitado(producto: ProductoResponse): void {
    this.quitarDeLaPantalla(producto.productoId);
    this.avisos.mostrar(`"${producto.nombre}" quitado de la lista.`);
  }

  protected pedirConfirmacionVaciar(): void {
    this.vaciarError.set('');
    this.confirmandoVaciar.set(true);
    // La barra de añadir está pegada abajo: se deja ver la confirmación entera antes de darle el foco.
    afterNextRender(
      () => {
        this.confirmarVaciar()?.nativeElement.scrollIntoView?.({ block: 'nearest', behavior: 'smooth' });
        this.mantenerCompradosButton()?.nativeElement.focus({ preventScroll: true });
      },
      { injector: this.injector },
    );
  }

  protected descartarVaciar(): void {
    this.confirmandoVaciar.set(false);
    this.vaciarError.set('');
    afterNextRender(() => this.vaciarButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected vaciarComprados(): void {
    const total = this.comprados().length;
    this.isVaciando.set(true);
    this.vaciarError.set('');
    this.productosService.vaciarComprados(this.grupoId, this.listaId).subscribe({
      next: () => {
        this.isVaciando.set(false);
        this.confirmandoVaciar.set(false);
        this.productos.update((productos) => productos.filter((producto) => !producto.comprado));
        this.actualizarRecuento();
        this.avisos.mostrar(
          total === 1 ? 'Quitado 1 producto comprado.' : `Quitados ${total} productos comprados.`,
        );
      },
      error: (error: HttpErrorResponse) => {
        this.isVaciando.set(false);
        this.vaciarError.set(
          error.status === 403
            ? 'Ya no formas parte de este grupo.'
            : error.status === 404
              ? 'Esta lista ya no existe.'
              : 'No hemos podido vaciar los comprados. Inténtalo de nuevo.',
        );
      },
    });
  }

  /** "Comprado por ti hoy a las 18:40". */
  protected textoComprado(producto: ProductoResponse): string {
    const quien = `Comprado por ${this.nombreDe(producto.compradoPor)}`;
    return producto.fechaCompra ? `${quien} ${textoMomentoCompra(producto.fechaCompra)}` : quien;
  }

  protected idEditar(producto: ProductoResponse): string {
    return `editar-producto-${producto.productoId}`;
  }

  /** "ti" si es el usuario de la sesión; si no, su nombre. */
  protected nombreDe(usuario: UsuarioResumen | null): string {
    if (!usuario) {
      return 'alguien';
    }
    return usuario.usuarioId === this.authService.usuario()?.usuarioId ? 'ti' : usuario.nombre;
  }

  private reemplazar(producto: ProductoResponse): void {
    this.productos.update((productos) =>
      productos.map((actual) => (actual.productoId === producto.productoId ? producto : actual)),
    );
    this.actualizarRecuento();
  }

  private quitarDeLaPantalla(productoId: number): void {
    this.productos.update((productos) => productos.filter((producto) => producto.productoId !== productoId));
    this.actualizarRecuento();
  }

  private marcarCambiando(productoId: number, cambiando: boolean): void {
    this.cambiando.update((actuales) => {
      const siguientes = new Set(actuales);
      if (cambiando) {
        siguientes.add(productoId);
      } else {
        siguientes.delete(productoId);
      }
      return siguientes;
    });
  }

  /** La cabecera (texto y barra de progreso) se calcula con lo que hay en pantalla. */
  private actualizarRecuento(): void {
    const totales = this.productos().length;
    const pendientes = this.pendientes().length;
    this.lista.update((lista) =>
      lista ? { ...lista, productosTotales: totales, productosPendientes: pendientes } : lista,
    );
  }

  private mensajeErrorMarcar(error: HttpErrorResponse, producto: ProductoResponse, marcar: boolean): string {
    if (error.status === 409) {
      return `"${producto.nombre}" ya vuelve a estar apuntado en la lista, así que este se queda en Comprados.`;
    }
    if (error.status === 403) {
      return 'Ya no formas parte de este grupo.';
    }
    return marcar
      ? `No hemos podido marcar "${producto.nombre}" como comprado. Inténtalo de nuevo.`
      : `No hemos podido devolver "${producto.nombre}" a Por comprar. Inténtalo de nuevo.`;
  }

  private esIdValido(id: number): boolean {
    return Number.isInteger(id) && id > 0;
  }

  private mostrarSinAcceso(motivo: Exclude<SinAcceso, null>): void {
    this.isLoading.set(false);
    this.sinAcceso.set(motivo);
    this.loadError.set(
      motivo === 'grupo'
        ? 'No formas parte de este grupo, así que no puedes ver sus listas.'
        : 'Esta lista no existe o se ha borrado.',
    );
  }
}
