import { HttpErrorResponse } from '@angular/common/http';
import {
  afterNextRender,
  Component,
  computed,
  ElementRef,
  inject,
  input,
  OnInit,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { GrupoResponse, InvitacionGrupoResponse } from '../../../core/models/grupo';
import { AmigoResponse, AmigosService } from '../../../core/services/amigos.service';
import { GruposService } from '../../../core/services/grupos.service';

/** Amigo que todavía no es miembro del grupo, marcando si ya tiene una invitación pendiente. */
interface Candidato {
  amigo: AmigoResponse;
  invitado: boolean;
}

/**
 * Diálogo para invitar a amigos del usuario a un grupo. Cualquier miembro puede invitar;
 * el amigo solo entra en el grupo cuando acepta la invitación.
 */
@Component({
  imports: [RouterLink],
  selector: 'app-invitar-amigos',
  styleUrls: ['../dialogo-grupo.css', './invitar-amigos.css'],
  templateUrl: './invitar-amigos.html',
})
export class InvitarAmigos implements OnInit {
  private readonly amigosService = inject(AmigosService);
  private readonly gruposService = inject(GruposService);

  readonly grupo = input.required<GrupoResponse>();
  /** Se emite con las invitaciones creadas. */
  readonly invitados = output<InvitacionGrupoResponse[]>();
  /** Se emite al cerrarse el diálogo, se haya invitado a alguien o no. */
  readonly cerrado = output<void>();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly amigos = signal<AmigoResponse[]>([]);
  private readonly invitacionesPendientes = signal<InvitacionGrupoResponse[]>([]);
  protected readonly isLoading = signal(true);
  protected readonly loadError = signal('');
  protected readonly seleccionados = signal<ReadonlySet<number>>(new Set());
  protected readonly isSaving = signal(false);
  protected readonly saveError = signal('');

  /** Amigos que aún no son miembros, con los ya invitados al final. */
  protected readonly candidatos = computed<Candidato[]>(() => {
    const miembros = new Set(this.grupo().miembros.map((miembro) => miembro.usuarioId));
    const invitados = new Set(this.invitacionesPendientes().map((invitacion) => invitacion.invitado.usuarioId));
    return this.amigos()
      .filter((amigo) => !miembros.has(amigo.usuarioId))
      .map((amigo) => ({ amigo, invitado: invitados.has(amigo.usuarioId) }))
      .sort(
        (a, b) =>
          Number(a.invitado) - Number(b.invitado) ||
          this.nombreCompleto(a.amigo).localeCompare(this.nombreCompleto(b.amigo), 'es'),
      );
  });

  /** Hay al menos un amigo al que se le puede enviar una invitación nueva. */
  protected readonly hayInvitables = computed(() => this.candidatos().some((candidato) => !candidato.invitado));

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal());
  }

  ngOnInit(): void {
    this.cargarDatos();
  }

  protected cargarDatos(): void {
    this.isLoading.set(true);
    this.loadError.set('');
    forkJoin({
      amigos: this.amigosService.listarAmigos(),
      invitaciones: this.gruposService.listarInvitacionesDelGrupo(this.grupo().grupoId),
    }).subscribe({
      next: ({ amigos, invitaciones }) => {
        this.amigos.set(amigos);
        this.invitacionesPendientes.set(invitaciones);
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
        this.loadError.set('No hemos podido cargar tus amigos. Inténtalo de nuevo.');
      },
    });
  }

  protected alternar(usuarioId: number, event: Event): void {
    const marcado = (event.target as HTMLInputElement).checked;
    this.saveError.set('');
    this.seleccionados.update((actuales) => {
      const siguientes = new Set(actuales);
      if (marcado) {
        siguientes.add(usuarioId);
      } else {
        siguientes.delete(usuarioId);
      }
      return siguientes;
    });
  }

  protected guardar(event: SubmitEvent): void {
    event.preventDefault();
    const amigosIds = [...this.seleccionados()];
    if (amigosIds.length === 0) {
      this.saveError.set('Elige al menos un amigo.');
      return;
    }

    this.isSaving.set(true);
    this.saveError.set('');
    this.gruposService.invitarAmigos(this.grupo().grupoId, { amigosIds }).subscribe({
      next: (invitaciones) => {
        this.isSaving.set(false);
        this.invitados.emit(invitaciones);
        this.cerrar();
      },
      error: (error: HttpErrorResponse) => {
        this.isSaving.set(false);
        this.saveError.set(this.mensajeError(error));
      },
    });
  }

  protected cerrar(): void {
    this.dialog().nativeElement.close();
  }

  /** Escape cierra el diálogo salvo mientras se está guardando. */
  protected alCancelar(event: Event): void {
    if (this.isSaving()) {
      event.preventDefault();
    }
  }

  /** Un clic en el fondo (fuera de la caja del diálogo) también lo cierra. */
  protected alPulsarFondo(event: MouseEvent): void {
    if (event.target === this.dialog().nativeElement && !this.isSaving()) {
      this.cerrar();
    }
  }

  protected iniciales(amigo: AmigoResponse): string {
    return `${amigo.nombre.charAt(0)}${amigo.apellidos?.charAt(0) ?? ''}`.toUpperCase();
  }

  protected nombreCompleto(amigo: AmigoResponse): string {
    return `${amigo.nombre} ${amigo.apellidos ?? ''}`.trim();
  }

  protected textoBoton(): string {
    const cantidad = this.seleccionados().size;
    if (this.isSaving()) {
      return 'Invitando...';
    }
    return cantidad > 0 ? `Invitar (${cantidad})` : 'Invitar';
  }

  private mensajeError(error: HttpErrorResponse): string {
    if (error.status === 409) {
      return 'Alguno de tus amigos ya está en el grupo o ya tiene una invitación. Cierra y vuelve a abrir para ver la lista actualizada.';
    }
    if (error.status === 400) {
      return 'Solo puedes invitar al grupo a personas que sean tus amigas.';
    }
    if (error.status === 403 || error.status === 404) {
      return 'Ya no formas parte de este grupo.';
    }
    return 'No hemos podido enviar las invitaciones. Inténtalo de nuevo más tarde.';
  }
}
