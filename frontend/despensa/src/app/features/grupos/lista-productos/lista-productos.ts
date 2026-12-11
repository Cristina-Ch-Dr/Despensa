import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { GrupoResponse } from '../../../core/models/grupo';
import { ListaResponse } from '../../../core/models/lista';
import { ProductoResponse, UnidadMedida } from '../../../core/models/producto';
import { UsuarioResumen } from '../../../core/models/usuario';
import { AuthService } from '../../../core/services/auth.service';
import { GruposService } from '../../../core/services/grupos.service';
import { ListasService } from '../../../core/services/listas.service';
import { ProductosService } from '../../../core/services/productos.service';
import { eventoPasado, plural, porcentajeComprado, textoFechaEvento, textoProductos } from '../textos-lista';
import { AnadirProducto } from './anadir-producto/anadir-producto';

const FORMATO_CANTIDAD = new Intl.NumberFormat('es', { maximumFractionDigits: 3 });

/** Cómo se lee cada unidad detrás de la cantidad: en singular y en plural. */
const UNIDADES: Record<UnidadMedida, [string, string]> = {
  UNIDADES: ['ud.', 'uds.'],
  KG: ['kg', 'kg'],
  G: ['g', 'g'],
  L: ['L', 'L'],
  ML: ['ml', 'ml'],
  PAQUETES: ['paquete', 'paquetes'],
};

/** Por qué no se puede ver la lista: el grupo es ajeno, o la lista (o el grupo) no existe. */
type SinAcceso = 'grupo' | 'lista' | null;

/**
 * Página de una lista de un grupo: sus productos, separados en lo que queda por comprar y lo
 * comprado, y un formulario para apuntar más. Solo pueden verla los miembros del grupo.
 */
@Component({
  imports: [RouterLink, AnadirProducto],
  selector: 'app-lista-productos',
  styleUrls: ['../listas-comun.css', './lista-productos.css'],
  templateUrl: './lista-productos.html',
})
export class ListaProductos implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly authService = inject(AuthService);
  private readonly gruposService = inject(GruposService);
  private readonly listasService = inject(ListasService);
  private readonly productosService = inject(ProductosService);

  protected readonly grupo = signal<GrupoResponse | null>(null);
  protected readonly lista = signal<ListaResponse | null>(null);
  protected readonly productos = signal<ProductoResponse[]>([]);
  protected readonly isLoading = signal(true);
  protected readonly loadError = signal('');
  protected readonly sinAcceso = signal<SinAcceso>(null);
  protected readonly successMessage = signal('');

  protected readonly pendientes = computed(() => this.productos().filter((producto) => !producto.comprado));
  protected readonly comprados = computed(() => this.productos().filter((producto) => producto.comprado));

  protected readonly textoFecha = textoFechaEvento;
  protected readonly eventoPasado = eventoPasado;
  protected readonly textoProductos = textoProductos;
  protected readonly porcentajeComprado = porcentajeComprado;
  protected readonly plural = plural;

  protected grupoId = 0;
  private listaId = 0;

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
    this.successMessage.set('');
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

  /** El producto nuevo va al final de lo pendiente, que es donde lo pone también la API. */
  protected productoAnadido(producto: ProductoResponse): void {
    this.productos.update((productos) => {
      const primerComprado = productos.findIndex((actual) => actual.comprado);
      const posicion = primerComprado === -1 ? productos.length : primerComprado;
      return [...productos.slice(0, posicion), producto, ...productos.slice(posicion)];
    });
    this.lista.update((lista) =>
      lista
        ? {
            ...lista,
            productosTotales: lista.productosTotales + 1,
            productosPendientes: lista.productosPendientes + 1,
          }
        : lista,
    );
    this.successMessage.set(`"${producto.nombre}" añadido a la lista.`);
  }

  protected limpiarMensaje(): void {
    this.successMessage.set('');
  }

  /** "2 kg", "1 ud.", "1,5 L"; vacío si el producto no lleva cantidad. */
  protected textoCantidad(producto: ProductoResponse): string {
    if (producto.cantidad === null) {
      return '';
    }
    const [singular, plural] = UNIDADES[producto.unidad ?? 'UNIDADES'];
    return `${FORMATO_CANTIDAD.format(producto.cantidad)} ${producto.cantidad === 1 ? singular : plural}`;
  }

  /** "ti" si es el usuario de la sesión; si no, su nombre. */
  protected nombreDe(usuario: UsuarioResumen | null): string {
    if (!usuario) {
      return 'alguien';
    }
    return usuario.usuarioId === this.authService.usuario()?.usuarioId ? 'ti' : usuario.nombre;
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
