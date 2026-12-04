import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  CrearGrupoRequest,
  GrupoResponse,
  InvitacionGrupoResponse,
  InvitarAmigosRequest,
} from '../models/grupo';

@Injectable({ providedIn: 'root' })
export class GruposService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/grupos`;

  // El usuario actual lo deduce la API a partir del token: no se envía su ID.

  listarGrupos(): Observable<GrupoResponse[]> {
    return this.http.get<GrupoResponse[]>(this.apiUrl);
  }

  crearGrupo(request: CrearGrupoRequest): Observable<GrupoResponse> {
    return this.http.post<GrupoResponse>(this.apiUrl, request);
  }

  // --- Invitaciones: cualquier miembro invita a sus amigos y el invitado acepta o rechaza. ---

  invitarAmigos(grupoId: number, request: InvitarAmigosRequest): Observable<InvitacionGrupoResponse[]> {
    return this.http.post<InvitacionGrupoResponse[]>(`${this.apiUrl}/${grupoId}/invitaciones`, request);
  }

  /** Invitaciones pendientes de un grupo del que el usuario es miembro. */
  listarInvitacionesDelGrupo(grupoId: number): Observable<InvitacionGrupoResponse[]> {
    return this.http.get<InvitacionGrupoResponse[]>(`${this.apiUrl}/${grupoId}/invitaciones`);
  }

  /** Invitaciones pendientes que ha recibido el usuario. */
  listarInvitacionesRecibidas(): Observable<InvitacionGrupoResponse[]> {
    return this.http.get<InvitacionGrupoResponse[]>(`${this.apiUrl}/invitaciones`);
  }

  aceptarInvitacion(invitacionId: number): Observable<InvitacionGrupoResponse> {
    return this.http.post<InvitacionGrupoResponse>(`${this.apiUrl}/invitaciones/${invitacionId}/aceptar`, null);
  }

  rechazarInvitacion(invitacionId: number): Observable<InvitacionGrupoResponse> {
    return this.http.post<InvitacionGrupoResponse>(`${this.apiUrl}/invitaciones/${invitacionId}/rechazar`, null);
  }
}
