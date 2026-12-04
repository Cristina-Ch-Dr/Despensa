import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit, output, signal } from '@angular/core';
import { InvitacionGrupoResponse } from '../../../core/models/grupo';
import { GruposService } from '../../../core/services/grupos.service';

export interface InvitacionRespondida {
  invitacion: InvitacionGrupoResponse;
  aceptada: boolean;
}

/**
 * Invitaciones a grupos que ha recibido el usuario. Solo se muestra si hay alguna pendiente
 * (o si ha fallado su carga), para no ocupar sitio en la pantalla de grupos.
 */
@Component({
  selector: 'app-invitaciones-recibidas',
  styleUrl: './invitaciones-recibidas.css',
  templateUrl: './invitaciones-recibidas.html',
})
export class InvitacionesRecibidas implements OnInit {
  private readonly gruposService = inject(GruposService);

  /** Se emite cuando el usuario acepta o rechaza una invitación. */
  readonly respondida = output<InvitacionRespondida>();

  protected readonly invitaciones = signal<InvitacionGrupoResponse[]>([]);
  protected readonly loadError = signal('');
  protected readonly actionError = signal('');
  /** Invitación que se está respondiendo, para bloquear sus botones. */
  protected readonly procesando = signal<number | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.loadError.set('');
    this.gruposService.listarInvitacionesRecibidas().subscribe({
      next: (invitaciones) => this.invitaciones.set(invitaciones),
      error: () => this.loadError.set('No hemos podido comprobar si tienes invitaciones a grupos.'),
    });
  }

  protected responder(invitacion: InvitacionGrupoResponse, aceptar: boolean): void {
    this.procesando.set(invitacion.invitacionId);
    this.actionError.set('');
    const peticion = aceptar
      ? this.gruposService.aceptarInvitacion(invitacion.invitacionId)
      : this.gruposService.rechazarInvitacion(invitacion.invitacionId);

    peticion.subscribe({
      next: () => {
        this.procesando.set(null);
        this.quitar(invitacion);
        this.respondida.emit({ invitacion, aceptada: aceptar });
      },
      error: (error: HttpErrorResponse) => {
        this.procesando.set(null);
        if (error.status === 404 || error.status === 409) {
          this.quitar(invitacion);
          this.actionError.set(`La invitación a "${invitacion.nombreGrupo}" ya no está disponible.`);
          return;
        }
        this.actionError.set('No hemos podido responder a la invitación. Inténtalo de nuevo.');
      },
    });
  }

  protected iniciales(invitacion: InvitacionGrupoResponse): string {
    const { nombre, apellidos } = invitacion.invitante;
    return `${nombre.charAt(0)}${apellidos?.charAt(0) ?? ''}`.toUpperCase();
  }

  protected nombreInvitante(invitacion: InvitacionGrupoResponse): string {
    const { nombre, apellidos } = invitacion.invitante;
    return `${nombre} ${apellidos ?? ''}`.trim();
  }

  private quitar(invitacion: InvitacionGrupoResponse): void {
    this.invitaciones.update((actuales) =>
      actuales.filter((actual) => actual.invitacionId !== invitacion.invitacionId),
    );
  }
}
