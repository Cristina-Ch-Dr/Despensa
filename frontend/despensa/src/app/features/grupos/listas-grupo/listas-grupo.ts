import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, ElementRef, inject, OnInit, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { GrupoResponse, MiembroGrupo } from '../../../core/models/grupo';
import { ListaResponse } from '../../../core/models/lista';
import { GruposService } from '../../../core/services/grupos.service';
import { ListasService } from '../../../core/services/listas.service';
import { DialogoLista, ListaGuardada } from './dialogo-lista/dialogo-lista';

/** Avatares de miembros que se muestran en la cabecera antes de resumir el resto con "+N". */
const MAX_AVATARES = 5;

const FORMATO_FECHA = new Intl.DateTimeFormat('es', { weekday: 'short', day: 'numeric', month: 'short' });

/** Estado del diálogo de lista: cerrado, creando una nueva o editando una existente. */
type DialogoAbierto = { modo: 'crear' } | { modo: 'editar'; lista: ListaResponse } | null;

/**
 * Página de un grupo con sus listas: crear, editar y borrar. Solo pueden verla sus miembros.
 * Abrir una lista para ver sus productos llegará con la gestión de productos.
 */
@Component({
  imports: [RouterLink, DialogoLista],
  selector: 'app-listas-grupo',
  styleUrl: './listas-grupo.css',
  templateUrl: './listas-grupo.html',
})
export class ListasGrupo implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly gruposService = inject(GruposService);
  private readonly listasService = inject(ListasService);

  private readonly nuevaListaButton = viewChild<ElementRef<HTMLButtonElement>>('nuevaListaButton');

  protected readonly maxAvatares = MAX_AVATARES;
  protected readonly grupo = signal<GrupoResponse | null>(null);
  protected readonly listas = signal<ListaResponse[]>([]);
  protected readonly isLoading = signal(true);
  protected readonly loadError = signal('');
  /** El grupo no existe o el usuario ya no es miembro: no tiene sentido reintentar. */
  protected readonly sinAcceso = signal(false);
  protected readonly successMessage = signal('');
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

  protected cerrarDialogo(): void {
    this.dialogo.set(null);
    if (this.disparadorDialogo?.isConnected) {
      this.disparadorDialogo.focus();
    } else {
      this.nuevaListaButton()?.nativeElement.focus();
    }
    this.disparadorDialogo = null;
  }

  /** "Hoy", "Mañana" o la fecha corta ("sáb, 21 dic") de un evento. */
  protected textoFecha(fecha: string): string {
    const dia = this.fechaLocal(fecha);
    const dias = Math.round((dia.getTime() - this.hoy().getTime()) / 86_400_000);
    if (dias === 0) {
      return 'Hoy';
    }
    if (dias === 1) {
      return 'Mañana';
    }
    const texto = FORMATO_FECHA.format(dia);
    return texto.charAt(0).toUpperCase() + texto.slice(1);
  }

  protected eventoPasado(lista: ListaResponse): boolean {
    return !!lista.fechaEvento && this.fechaLocal(lista.fechaEvento) < this.hoy();
  }

  protected textoProductos(lista: ListaResponse): string {
    if (lista.productosTotales === 0) {
      return 'Sin productos todavía';
    }
    if (lista.productosPendientes === 0) {
      return `Todo comprado (${this.plural(lista.productosTotales, 'producto', 'productos')})`;
    }
    return `${lista.productosPendientes} por comprar de ${lista.productosTotales}`;
  }

  /** Porcentaje comprado, para la barra de progreso de cada tarjeta. */
  protected porcentajeComprado(lista: ListaResponse): number {
    if (lista.productosTotales === 0) {
      return 0;
    }
    return Math.round(((lista.productosTotales - lista.productosPendientes) / lista.productosTotales) * 100);
  }

  protected iniciales(miembro: MiembroGrupo): string {
    return `${miembro.nombre.charAt(0)}${miembro.apellidos?.charAt(0) ?? ''}`.toUpperCase();
  }

  protected nombresMiembros(grupo: GrupoResponse): string {
    return grupo.miembros.map((miembro) => `${miembro.nombre} ${miembro.apellidos}`.trim()).join(', ');
  }

  protected plural(cantidad: number, singular: string, plural: string): string {
    return `${cantidad} ${cantidad === 1 ? singular : plural}`;
  }

  private recargarListas(): void {
    this.listasService.listarListas(this.grupoId).subscribe({
      next: (listas) => this.listas.set(listas),
      // Si falla, se queda lo que ya se ve: está actualizado, solo puede variar el orden.
      error: () => undefined,
    });
  }

  private cambiarNumeroListas(diferencia: number): void {
    this.grupo.update((grupo) => (grupo ? { ...grupo, numeroListas: grupo.numeroListas + diferencia } : grupo));
  }

  private mostrarSinAcceso(): void {
    this.isLoading.set(false);
    this.sinAcceso.set(true);
    this.loadError.set('Este grupo no existe o ya no formas parte de él.');
  }

  /** Las fechas de evento llegan como "AAAA-MM-DD": se leen en hora local para no cambiar de día. */
  private fechaLocal(fecha: string): Date {
    const [anio, mes, dia] = fecha.split('-').map(Number);
    return new Date(anio, mes - 1, dia);
  }

  private hoy(): Date {
    const ahora = new Date();
    return new Date(ahora.getFullYear(), ahora.getMonth(), ahora.getDate());
  }
}
