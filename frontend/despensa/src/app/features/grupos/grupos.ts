import { HttpErrorResponse } from '@angular/common/http';
import {
  afterNextRender,
  Component,
  ElementRef,
  inject,
  Injector,
  OnInit,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { GrupoResponse, InvitacionGrupoResponse, MiembroGrupo } from '../../core/models/grupo';
import { GruposService } from '../../core/services/grupos.service';
import { AjustesGrupo, SalidaGrupo } from './ajustes-grupo/ajustes-grupo';
import { InvitacionesRecibidas, InvitacionRespondida } from './invitaciones-recibidas/invitaciones-recibidas';
import { InvitarAmigos } from './invitar-amigos/invitar-amigos';

/** Avatares de miembros que se muestran en cada tarjeta antes de resumir el resto con "+N". */
const MAX_AVATARES = 4;

@Component({
  imports: [AjustesGrupo, InvitacionesRecibidas, InvitarAmigos, RouterLink],
  selector: 'app-grupos',
  styleUrl: './grupos.css',
  templateUrl: './grupos.html',
})
export class Grupos implements OnInit {
  private readonly gruposService = inject(GruposService);
  private readonly injector = inject(Injector);

  private readonly nombreInput = viewChild<ElementRef<HTMLInputElement>>('nombreInput');
  private readonly nuevoGrupoButton = viewChild<ElementRef<HTMLButtonElement>>('nuevoGrupoButton');

  protected readonly maxAvatares = MAX_AVATARES;
  protected readonly grupos = signal<GrupoResponse[]>([]);
  protected readonly isLoading = signal(false);
  protected readonly loadError = signal('');
  protected readonly mostrarFormulario = signal(false);
  protected readonly isCreating = signal(false);
  protected readonly createError = signal('');
  protected readonly successMessage = signal('');
  /** Grupo cuyo diálogo de "Invitar amigos" está abierto. */
  protected readonly grupoInvitando = signal<GrupoResponse | null>(null);
  /** Grupo cuyo diálogo de "Ajustes" está abierto. */
  protected readonly grupoAjustes = signal<GrupoResponse | null>(null);
  /** Botón que abrió el diálogo, para devolverle el foco al cerrarlo. */
  private disparadorDialogo: HTMLElement | null = null;

  ngOnInit(): void {
    this.cargarGrupos();
  }

  protected cargarGrupos(): void {
    this.isLoading.set(true);
    this.loadError.set('');
    this.gruposService.listarGrupos().subscribe({
      next: (grupos) => {
        this.grupos.set(grupos);
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
        this.loadError.set('No hemos podido cargar tus grupos. Inténtalo de nuevo.');
      },
    });
  }

  protected abrirFormulario(): void {
    this.createError.set('');
    this.successMessage.set('');
    this.mostrarFormulario.set(true);
    afterNextRender(() => this.nombreInput()?.nativeElement.focus(), { injector: this.injector });
  }

  protected cerrarFormulario(): void {
    this.mostrarFormulario.set(false);
    this.createError.set('');
    afterNextRender(() => this.nuevoGrupoButton()?.nativeElement.focus(), { injector: this.injector });
  }

  protected crearGrupo(event: SubmitEvent): void {
    event.preventDefault();
    const form = event.currentTarget as HTMLFormElement;
    const datos = new FormData(form);
    const nombre = String(datos.get('nombre') ?? '').trim();
    const descripcion = String(datos.get('descripcion') ?? '').trim();

    this.createError.set('');
    this.successMessage.set('');
    if (!nombre) {
      this.createError.set('Ponle un nombre al grupo.');
      this.nombreInput()?.nativeElement.focus();
      return;
    }

    this.isCreating.set(true);
    this.gruposService.crearGrupo({ nombre, descripcion: descripcion || null }).subscribe({
      next: (grupo) => {
        this.isCreating.set(false);
        // La API los devuelve del más reciente al más antiguo: el nuevo va el primero.
        this.grupos.update((grupos) => [grupo, ...grupos]);
        form.reset();
        this.cerrarFormulario();
        this.successMessage.set(`Grupo "${grupo.nombre}" creado.`);
      },
      error: (error: HttpErrorResponse) => {
        this.isCreating.set(false);
        this.createError.set(this.mensajeErrorCreacion(error));
      },
    });
  }

  protected abrirInvitarAmigos(grupo: GrupoResponse, event: MouseEvent): void {
    this.disparadorDialogo = event.currentTarget as HTMLElement;
    this.successMessage.set('');
    this.grupoInvitando.set(grupo);
  }

  protected amigosInvitados(invitaciones: InvitacionGrupoResponse[]): void {
    const nombres = invitaciones.map((invitacion) => invitacion.invitado.nombre);
    const quienes = new Intl.ListFormat('es', { type: 'conjunction' }).format(nombres);
    this.successMessage.set(
      `${invitaciones.length === 1 ? 'Invitación enviada' : 'Invitaciones enviadas'} a ${quienes}.`,
    );
  }

  protected cerrarInvitarAmigos(): void {
    this.grupoInvitando.set(null);
    this.disparadorDialogo?.focus();
    this.disparadorDialogo = null;
  }

  protected abrirAjustes(grupo: GrupoResponse, event: MouseEvent): void {
    this.disparadorDialogo = event.currentTarget as HTMLElement;
    this.successMessage.set('');
    this.grupoAjustes.set(grupo);
  }

  protected grupoActualizado(actualizado: GrupoResponse): void {
    this.grupos.update((grupos) =>
      grupos.map((grupo) => (grupo.grupoId === actualizado.grupoId ? actualizado : grupo)),
    );
    // El diálogo compara el formulario con este grupo para saber si quedan cambios por guardar.
    this.grupoAjustes.set(actualizado);
  }

  protected grupoAbandonado({ grupo, borrado }: SalidaGrupo): void {
    this.grupos.update((grupos) => grupos.filter((actual) => actual.grupoId !== grupo.grupoId));
    // El botón que abrió el diálogo desaparece con la tarjeta: el foco vuelve a "Nuevo grupo".
    this.disparadorDialogo = null;
    this.successMessage.set(
      borrado
        ? `Has salido de "${grupo.nombre}" y el grupo se ha borrado.`
        : `Has salido de "${grupo.nombre}".`,
    );
  }

  protected cerrarAjustes(): void {
    this.grupoAjustes.set(null);
    if (this.disparadorDialogo?.isConnected) {
      this.disparadorDialogo.focus();
    } else {
      this.nuevoGrupoButton()?.nativeElement.focus();
    }
    this.disparadorDialogo = null;
  }

  protected invitacionRespondida({ invitacion, aceptada }: InvitacionRespondida): void {
    if (aceptada) {
      // El grupo trae miembros y listas que no vienen en la invitación: se recarga el listado.
      this.cargarGrupos();
      this.successMessage.set(`Te has unido a "${invitacion.nombreGrupo}".`);
    } else {
      this.successMessage.set(`Has rechazado la invitación a "${invitacion.nombreGrupo}".`);
    }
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

  private mensajeErrorCreacion(error: HttpErrorResponse): string {
    if (error.status === 409) {
      return 'Ya tienes un grupo con ese nombre. Elige otro.';
    }
    if (error.status === 400) {
      return 'Revisa los datos: el nombre es obligatorio (máx. 50 caracteres) y la descripción admite hasta 255.';
    }
    return 'No hemos podido crear el grupo. Inténtalo de nuevo más tarde.';
  }
}
