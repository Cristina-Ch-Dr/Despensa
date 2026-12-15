import { afterNextRender, Component, computed, ElementRef, inject, Injector, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { GrupoResponse, MiembroGrupo } from '../../core/models/grupo';
import { ListaInicio } from '../../core/models/lista';
import { AuthService } from '../../core/services/auth.service';
import { AvisosService } from '../../core/services/avisos.service';
import { GruposService } from '../../core/services/grupos.service';
import { InicioService } from '../../core/services/inicio.service';
import { ListasService } from '../../core/services/listas.service';
import { plural } from '../grupos/textos-lista';
import { TarjetaLista } from './tarjeta-lista/tarjeta-lista';

/** Avatares que se ven en la tarjeta de un grupo antes de resumir el resto con "+N". */
const MAX_AVATARES = 3;

/**
 * Pantalla de inicio. Arriba, en grande, las listas del usuario de todos sus grupos: primero las
 * que ha anclado y después las que se han movido hace poco, cada una con una vista previa de lo que
 * queda por comprar. Debajo, sus grupos en tarjetas pequeñas para entrar en ellos.
 */
@Component({
  imports: [RouterLink, TarjetaLista],
  selector: 'app-home',
  styleUrls: ['../grupos/listas-comun.css', './home.css'],
  templateUrl: './home.html',
})
export class Home implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly avisos = inject(AvisosService);
  private readonly inicioService = inject(InicioService);
  private readonly gruposService = inject(GruposService);
  private readonly listasService = inject(ListasService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  protected readonly maxAvatares = MAX_AVATARES;
  protected readonly plural = plural;

  protected readonly nombre = computed(() => this.authService.usuario()?.nombre ?? '');
  protected readonly listas = signal<ListaInicio[]>([]);
  protected readonly grupos = signal<GrupoResponse[]>([]);
  protected readonly ancladas = computed(() => this.listas().filter((lista) => lista.anclada));
  protected readonly recientes = computed(() => this.listas().filter((lista) => !lista.anclada));
  protected readonly isLoading = signal(true);
  protected readonly loadError = signal('');
  protected readonly actionError = signal('');
  /**
   * Listas cuyo anclaje se está guardando, para no mandar dos cambios a la vez. El botón no se
   * desactiva mientras tanto porque perdería el foco.
   */
  protected readonly anclando = signal<ReadonlySet<number>>(new Set());

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.isLoading.set(true);
    this.loadError.set('');
    forkJoin({
      listas: this.inicioService.listasDelInicio(),
      grupos: this.gruposService.listarGrupos(),
    }).subscribe({
      next: ({ listas, grupos }) => {
        this.listas.set(listas);
        this.grupos.set(grupos);
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
        this.loadError.set('No hemos podido cargar tu inicio. Inténtalo de nuevo.');
      },
    });
  }

  /**
   * Ancla la lista o la quita del inicio. Al cambiar de bloque cambia de sitio, así que después se
   * vuelve a pedir el orden a la API y el foco sigue al botón de esa lista para no perderse.
   */
  protected cambiarAnclaje(lista: ListaInicio): void {
    if (this.anclando().has(lista.listaId)) {
      return;
    }
    const anclar = !lista.anclada;
    this.actionError.set('');
    this.anclando.update((ids) => new Set(ids).add(lista.listaId));

    const peticion = anclar
      ? this.listasService.anclarLista(lista.grupoId, lista.listaId)
      : this.listasService.desanclarLista(lista.grupoId, lista.listaId);
    peticion.pipe(finalize(() => this.dejarDeAnclar(lista.listaId))).subscribe({
      next: () => {
        this.listas.update((listas) =>
          listas.map((actual) => (actual.listaId === lista.listaId ? { ...actual, anclada: anclar } : actual)),
        );
        this.avisos.mostrar(anclar
          ? `"${lista.nombre}" anclada en tu inicio.`
          : `"${lista.nombre}" ya no está anclada.`);
        this.enfocarAnclaje(lista.listaId);
        this.recargarListas(lista.listaId);
      },
      error: () => this.actionError.set(anclar
        ? `No hemos podido anclar "${lista.nombre}". Inténtalo de nuevo.`
        : `No hemos podido desanclar "${lista.nombre}". Inténtalo de nuevo.`),
    });
  }

  protected iniciales(miembro: MiembroGrupo): string {
    return `${miembro.nombre.charAt(0)}${miembro.apellidos?.charAt(0) ?? ''}`.toUpperCase();
  }

  protected nombresMiembros(grupo: GrupoResponse): string {
    return grupo.miembros.map((miembro) => `${miembro.nombre} ${miembro.apellidos}`.trim()).join(', ');
  }

  private recargarListas(listaId: number): void {
    this.inicioService.listasDelInicio().subscribe({
      next: (listas) => {
        this.listas.set(listas);
        this.enfocarAnclaje(listaId);
      },
      // Si falla, se queda lo que ya se ve: el anclaje está guardado, solo puede variar el orden.
      error: () => undefined,
    });
  }

  /** Devuelve el foco al botón de anclar de la lista; si la lista ya no sale en el inicio, al título. */
  private enfocarAnclaje(listaId: number): void {
    afterNextRender(
      () => {
        const elemento = this.host.nativeElement;
        const boton = elemento.querySelector<HTMLButtonElement>(`[data-lista-id="${listaId}"] .home-list__pin`);
        const destino = boton ?? elemento.querySelector<HTMLElement>('#home-lists-title');
        destino?.focus();
      },
      { injector: this.injector },
    );
  }

  private dejarDeAnclar(listaId: number): void {
    this.anclando.update((ids) => {
      const restantes = new Set(ids);
      restantes.delete(listaId);
      return restantes;
    });
  }
}
