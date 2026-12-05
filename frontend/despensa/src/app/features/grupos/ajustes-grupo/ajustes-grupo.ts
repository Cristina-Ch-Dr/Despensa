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
import { GrupoResponse, InvitacionGrupoResponse, MiembroGrupo } from '../../../core/models/grupo';
import { AuthService } from '../../../core/services/auth.service';
import { GruposService } from '../../../core/services/grupos.service';

/** Resultado de salir de un grupo: si era el último miembro, la API lo ha borrado. */
export interface SalidaGrupo {
  grupo: GrupoResponse;
  borrado: boolean;
}

/**
 * Diálogo de ajustes de un grupo: editar nombre y descripción, cancelar invitaciones pendientes
 * y salir del grupo. Todos los miembros tienen el mismo poder, así que cualquiera puede hacerlo todo.
 */
@Component({
  selector: 'app-ajustes-grupo',
  styleUrls: ['../dialogo-grupo.css', './ajustes-grupo.css'],
  templateUrl: './ajustes-grupo.html',
})
export class AjustesGrupo implements OnInit {
  private readonly gruposService = inject(GruposService);
  private readonly authService = inject(AuthService);
  private readonly injector = inject(Injector);

  readonly grupo = input.required<GrupoResponse>();
  /** Se emite con el grupo tras guardar sus cambios. */
  readonly actualizado = output<GrupoResponse>();
  /** Se emite tras salir del grupo; el diálogo se cierra a continuación. */
  readonly salido = output<SalidaGrupo>();
  /** Se emite al cerrarse el diálogo, haya cambios o no. */
  readonly cerrado = output<void>();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly nombreInput = viewChild<ElementRef<HTMLInputElement>>('nombreInput');
  private readonly quedarmeButton = viewChild<ElementRef<HTMLButtonElement>>('quedarmeButton');
  private readonly salirButton = viewChild<ElementRef<HTMLButtonElement>>('salirButton');

  // --- Datos del grupo ---
  protected readonly nombre = signal('');
  protected readonly descripcion = signal('');
  protected readonly isSaving = signal(false);
  protected readonly saveError = signal('');
  protected readonly saveSuccess = signal('');
  /** Hay algo que guardar: el formulario difiere de lo que hay en la API. */
  protected readonly hayCambios = computed(
    () =>
      this.nombre().trim() !== this.grupo().nombre ||
      (this.descripcion().trim() || null) !== (this.grupo().descripcion ?? null),
  );

  // --- Invitaciones pendientes ---
  protected readonly invitaciones = signal<InvitacionGrupoResponse[]>([]);
  protected readonly isLoadingInvitaciones = signal(true);
  protected readonly invitacionesError = signal('');
  protected readonly cancelando = signal<number | null>(null);
  protected readonly cancelError = signal('');

  // --- Salir del grupo ---
  protected readonly confirmandoSalida = signal(false);
  protected readonly isLeaving = signal(false);
  protected readonly leaveError = signal('');
  /** Si el usuario es el único miembro, salir borra el grupo. */
  protected readonly soyUltimoMiembro = computed(() => this.grupo().miembros.length <= 1);

  /** Mientras hay una petición en marcha no se puede cerrar el diálogo. */
  protected readonly ocupado = computed(
    () => this.isSaving() || this.isLeaving() || this.cancelando() !== null,
  );

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal());
  }

  ngOnInit(): void {
    this.rellenarFormulario(this.grupo());
    this.cargarInvitaciones();
  }

  protected cargarInvitaciones(): void {
    this.isLoadingInvitaciones.set(true);
    this.invitacionesError.set('');
    this.gruposService.listarInvitacionesDelGrupo(this.grupo().grupoId).subscribe({
      next: (invitaciones) => {
        this.invitaciones.set(invitaciones);
        this.isLoadingInvitaciones.set(false);
      },
      error: () => {
        this.isLoadingInvitaciones.set(false);
        this.invitacionesError.set('No hemos podido cargar las invitaciones pendientes.');
      },
    });
  }

  protected alEscribir(campo: 'nombre' | 'descripcion', event: Event): void {
    const valor = (event.target as HTMLInputElement | HTMLTextAreaElement).value;
    (campo === 'nombre' ? this.nombre : this.descripcion).set(valor);
    this.saveError.set('');
    this.saveSuccess.set('');
  }

  protected guardar(event: SubmitEvent): void {
    event.preventDefault();
    const nombre = this.nombre().trim();
    const descripcion = this.descripcion().trim();
    this.saveError.set('');
    this.saveSuccess.set('');
    if (!nombre) {
      this.saveError.set('El grupo necesita un nombre.');
      this.nombreInput()?.nativeElement.focus();
      return;
    }
    if (!this.hayCambios()) {
      return;
    }

    this.isSaving.set(true);
    this.gruposService
      .editarGrupo(this.grupo().grupoId, { nombre, descripcion: descripcion || null })
      .subscribe({
        next: (grupo) => {
          this.isSaving.set(false);
          this.rellenarFormulario(grupo);
          this.actualizado.emit(grupo);
          this.saveSuccess.set('Cambios guardados.');
        },
        error: (error: HttpErrorResponse) => {
          this.isSaving.set(false);
          this.saveError.set(this.mensajeErrorGuardar(error));
        },
      });
  }

  protected cancelarInvitacion(invitacion: InvitacionGrupoResponse): void {
    this.cancelando.set(invitacion.invitacionId);
    this.cancelError.set('');
    this.gruposService.cancelarInvitacion(invitacion.invitacionId).subscribe({
      next: () => this.quitarInvitacion(invitacion),
      error: (error: HttpErrorResponse) => {
        if (error.status === 404 || error.status === 409) {
          // Ya no estaba pendiente (la aceptaron, rechazaron o cancelaron a la vez): se quita igualmente.
          this.quitarInvitacion(invitacion);
          return;
        }
        this.cancelando.set(null);
        this.cancelError.set(`No hemos podido cancelar la invitación a ${invitacion.invitado.nombre}.`);
      },
    });
  }

  protected pedirConfirmacionSalida(): void {
    this.leaveError.set('');
    this.confirmandoSalida.set(true);
    afterNextRender(() => this.quedarmeButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected descartarSalida(): void {
    this.confirmandoSalida.set(false);
    this.leaveError.set('');
    afterNextRender(() => this.salirButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected salir(): void {
    const grupo = this.grupo();
    const borrado = this.soyUltimoMiembro();
    this.isLeaving.set(true);
    this.leaveError.set('');
    this.gruposService.salirDelGrupo(grupo.grupoId).subscribe({
      next: () => {
        this.isLeaving.set(false);
        this.salido.emit({ grupo, borrado });
        this.cerrar();
      },
      error: (error: HttpErrorResponse) => {
        this.isLeaving.set(false);
        if (error.status === 403 || error.status === 404) {
          // Ya no era miembro (o el grupo ya no existe): para la pantalla es lo mismo que haber salido.
          this.salido.emit({ grupo, borrado: false });
          this.cerrar();
          return;
        }
        this.leaveError.set('No hemos podido sacarte del grupo. Inténtalo de nuevo más tarde.');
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

  protected iniciales(persona: MiembroGrupo): string {
    return `${persona.nombre.charAt(0)}${persona.apellidos?.charAt(0) ?? ''}`.toUpperCase();
  }

  protected nombreCompleto(persona: MiembroGrupo): string {
    return `${persona.nombre} ${persona.apellidos ?? ''}`.trim();
  }

  protected quienInvito(invitacion: InvitacionGrupoResponse): string {
    return invitacion.invitante.usuarioId === this.authService.usuario()?.usuarioId
      ? 'ti'
      : this.nombreCompleto(invitacion.invitante);
  }

  protected textoListas(): string {
    const listas = this.grupo().numeroListas;
    if (listas === 0) {
      return '';
    }
    return listas === 1 ? ' con su lista' : ` con sus ${listas} listas`;
  }

  private quitarInvitacion(invitacion: InvitacionGrupoResponse): void {
    this.cancelando.set(null);
    this.invitaciones.update((actuales) =>
      actuales.filter((actual) => actual.invitacionId !== invitacion.invitacionId),
    );
  }

  private rellenarFormulario(grupo: GrupoResponse): void {
    this.nombre.set(grupo.nombre);
    this.descripcion.set(grupo.descripcion ?? '');
  }

  private mensajeErrorGuardar(error: HttpErrorResponse): string {
    if (error.status === 409) {
      return 'Ya tienes otro grupo con ese nombre. Elige otro.';
    }
    if (error.status === 400) {
      return 'Revisa los datos: el nombre es obligatorio (máx. 50 caracteres) y la descripción admite hasta 255.';
    }
    if (error.status === 403 || error.status === 404) {
      return 'Ya no formas parte de este grupo.';
    }
    return 'No hemos podido guardar los cambios. Inténtalo de nuevo más tarde.';
  }
}
