import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { GrupoResponse, MiembroGrupo } from '../../../core/models/grupo';
import { ListaResponse } from '../../../core/models/lista';
import { GruposService } from '../../../core/services/grupos.service';
import { ListasService } from '../../../core/services/listas.service';
import { eventoPasado, plural, porcentajeComprado, textoFechaEvento, textoProductos } from '../textos-lista';
import { DialogoLista, ListaGuardada } from './dialogo-lista/dialogo-lista';

/** Avatares de miembros que se muestran en la cabecera antes de resumir el resto con "+N". */
const MAX_AVATARES = 5;

/** Estado del diálogo de lista: cerrado, creando una nueva o editando una existente. */
type DialogoAbierto = { modo: 'crear' } | { modo: 'editar'; lista: ListaResponse } | null;

/**
 * Página de un grupo con sus listas: crear, editar, borrar y anclar en el inicio. Solo pueden verla
 * sus miembros. Cada tarjeta lleva a la página de la lista, con sus productos.
 */
@Component({
  imports: [RouterLink, DialogoLista],
  selector: 'app-listas-grupo',
  styleUrls: ['../listas-comun.css', './listas-grupo.css'],
  templateUrl: './listas-grupo.html',
})
export class ListasGrupo implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly gruposService = inject(GruposService);
  private readonly listasService = inject(ListasService);

  private readonly nuevaListaButton = viewChild<ElementRef<HTMLButtonElement>>('nuevaListaButton');

  protected readonly maxAvatares = MAX_AVATARES;
  protected readonly textoFecha = textoFechaEvento;
  protected readonly eventoPasado = eventoPasado;
  protected readonly textoProductos = textoProductos;
  protected readonly porcentajeComprado = porcentajeComprado;
  protected readonly plural = plural;
  protected readonly grupo = signal<GrupoResponse | null>(null);
  protected readonly listas = signal<ListaResponse[]>([]);
  protected readonly isLoading = signal(true);
  protected readonly loadError = signal('');
  /** El grupo no existe o el usuario ya no es miembro: no tiene sentido reintentar. */
  protected readonly sinAcceso = signal(false);
  protected readonly successMessage = signal('');
  protected readonly actionError = signal('');
  /**
   * Listas cuyo anclaje se está guardando, para no mandar dos cambios a la vez. El botón no se
   * desactiva mientras tanto porque perdería el foco.
   */
  protected readonly anclando = signal<ReadonlySet<number>>(new Set());
  protected readonly dialogo = signal<DialogoAbierto>(null);
  protected readonly listaEditando = computed(() => {
    const dialogo = this.dialogo();
    return dialogo?.modo === 'editar' ? dialogo.lista : null;
  });

  private grupoId = 0;
  /** Botón que abrió el diálogo, para devolverle el foco al cerrarlo. */
  private disparadorDialogo: HTMLElement | null = null;

  ngOnInit(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.grupoId = Number(params.get('grupoId'));
      this.cargar();
    });
  }

  protected cargar(): void {
    this.isLoading.set(true);
    this.loadError.set('');
    this.sinAcceso.set(false);
    if (!Number.isInteger(this.grupoId) || this.grupoId <= 0) {
      this.mostrarSinAcceso();
      return;
    }
    forkJoin({
      grupo: this.gruposService.obtenerGrupo(this.grupoId),
      listas: this.listasService.listarListas(this.grupoId),
    }).subscribe({
      next: ({ grupo, listas }) => {
        this.grupo.set(grupo);
        this.listas.set(listas);
        this.isLoading.set(false);
      },
      error: (error: HttpErrorResponse) => {
        if (error.status === 403 || error.status === 404) {
          this.mostrarSinAcceso();
          return;
        }
        this.isLoading.set(false);
        this.loadError.set('No hemos podido cargar las listas del grupo. Inténtalo de nuevo.');
      },
    });
  }

  protected abrirNuevaLista(event: MouseEvent): void {
    this.disparadorDialogo = event.currentTarget as HTMLElement;
    this.successMessage.set('');
    this.dialogo.set({ modo: 'crear' });
  }

  protected abrirEditar(lista: ListaResponse, event: MouseEvent): void {
    this.disparadorDialogo = event.currentTarget as HTMLElement;
    this.successMessage.set('');
    this.dialogo.set({ modo: 'editar', lista });
  }

  protected listaGuardada({ lista, creada }: ListaGuardada): void {
    if (creada) {
      this.listas.update((listas) => [lista, ...listas]);
      this.cambiarNumeroListas(1);
      this.successMessage.set(`Lista "${lista.nombre}" creada.`);
    } else {
      this.listas.update((listas) => listas.map((actual) => (actual.listaId === lista.listaId ? lista : actual)));
      this.successMessage.set(`Lista "${lista.nombre}" guardada.`);
    }
    // El orden depende de las fechas de los eventos: se pide a la API sin quitar lo que ya se ve.
    this.recargarListas();
  }

  protected listaBorrada(lista: ListaResponse): void {
    this.listas.update((listas) => listas.filter((actual) => actual.listaId !== lista.listaId));
    this.cambiarNumeroListas(-1);
    // El botón que abrió el diálogo desaparece con la tarjeta: el foco vuelve a "Nueva lista".
    this.disparadorDialogo = null;
    this.successMessage.set(`Lista "${lista.nombre}" borrada.`);
  }

  /**
   * Ancla la lista en el inicio del usuario o la quita. Se ve al momento y, si la API falla, vuelve
   * a como estaba y lo explica.
   */
  protected cambiarAnclaje(lista: ListaResponse): void {
    if (this.anclando().has(lista.listaId)) {
      return;
    }
    const anclar = !lista.anclada;
    this.successMessage.set('');
    this.actionError.set('');
    this.marcarAnclada(lista.listaId, anclar);
    this.anclando.update((ids) => new Set(ids).add(lista.listaId));

    const peticion = anclar
      ? this.listasService.anclarLista(this.grupoId, lista.listaId)
      : this.listasService.desanclarLista(this.grupoId, lista.listaId);
    peticion.pipe(finalize(() => this.anclando.update((ids) => {
      const restantes = new Set(ids);
      restantes.delete(lista.listaId);
      return restantes;
    }))).subscribe({
      next: () => this.successMessage.set(anclar
        ? `"${lista.nombre}" está ahora en tu inicio.`
        : `"${lista.nombre}" ya no está anclada en tu inicio.`),
      error: () => {
        this.marcarAnclada(lista.listaId, !anclar);
        this.actionError.set(anclar
          ? `No hemos podido anclar "${lista.nombre}". Inténtalo de nuevo.`
          : `No hemos podido quitar "${lista.nombre}" del inicio. Inténtalo de nuevo.`);
      },
    });
  }

  protected cerrarDialogo(): void {
    this.dialogo.set(null);
    if (this.disparadorDialogo?.isConnected) {
      this.disparadorDialogo.focus();
    } else {
      this.nuevaListaButton()?.nativeElement.focus();
    }
    this.disparadorDialogo = null;
  }

  protected iniciales(miembro: MiembroGrupo): string {
    return `${miembro.nombre.charAt(0)}${miembro.apellidos?.charAt(0) ?? ''}`.toUpperCase();
  }

  protected nombresMiembros(grupo: GrupoResponse): string {
    return grupo.miembros.map((miembro) => `${miembro.nombre} ${miembro.apellidos}`.trim()).join(', ');
  }

  private recargarListas(): void {
    this.listasService.listarListas(this.grupoId).subscribe({
      next: (listas) => this.listas.set(listas),
      // Si falla, se queda lo que ya se ve: está actualizado, solo puede variar el orden.
      error: () => undefined,
    });
  }

  private marcarAnclada(listaId: number, anclada: boolean): void {
    this.listas.update((listas) => listas.map((actual) => (actual.listaId === listaId ? { ...actual, anclada } : actual)));
  }

  private cambiarNumeroListas(diferencia: number): void {
    this.grupo.update((grupo) => (grupo ? { ...grupo, numeroListas: grupo.numeroListas + diferencia } : grupo));
  }

  private mostrarSinAcceso(): void {
    this.isLoading.set(false);
    this.sinAcceso.set(true);
    this.loadError.set('Este grupo no existe o ya no formas parte de él.');
  }
}
