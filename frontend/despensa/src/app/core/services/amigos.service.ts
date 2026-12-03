import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { environment } from '../../../environments/environment';
import { Observable } from 'rxjs';

export interface EnviarSolicitudAmistadRequest {
  emailDestinatario: string;
}

export type EstadoSolicitudAmistad = 'PENDIENTE' | 'ACEPTADA' | 'RECHAZADA';

export interface SolicitudAmistadResponse {
  solicitudId: number;
  solicitante: AmigoResponse;
  destinatario: AmigoResponse;
  estado: EstadoSolicitudAmistad;
}

export type DireccionSolicitudAmistad = 'RECIBIDAS' | 'ENVIADAS';

export interface AmigoResponse {
  usuarioId: number;
  nombre: string;
  apellidos: string;
  email: string;
}

@Injectable({ providedIn: 'root' })
export class AmigosService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/amigos`;

  // El usuario actual lo deduce la API a partir del token: no se envía su ID.

  listarAmigos(): Observable<AmigoResponse[]> {
    return this.http.get<AmigoResponse[]>(this.apiUrl);
  }

  listarSolicitudes(direccion: DireccionSolicitudAmistad): Observable<SolicitudAmistadResponse[]> {
    return this.http.get<SolicitudAmistadResponse[]>(`${this.apiUrl}/solicitudes`, {
      params: { estado: 'PENDIENTE', direccion },
    });
  }

  enviarSolicitud(
    request: EnviarSolicitudAmistadRequest,
  ): Observable<SolicitudAmistadResponse> {
    return this.http.post<SolicitudAmistadResponse>(`${this.apiUrl}/solicitudes`, request);
  }

  aceptarSolicitud(solicitudId: number): Observable<SolicitudAmistadResponse> {
    return this.http.post<SolicitudAmistadResponse>(
      `${this.apiUrl}/solicitudes/${solicitudId}/aceptar`,
      null,
    );
  }

  rechazarSolicitud(solicitudId: number): Observable<SolicitudAmistadResponse> {
    return this.http.post<SolicitudAmistadResponse>(
      `${this.apiUrl}/solicitudes/${solicitudId}/rechazar`,
      null,
    );
  }

  cancelarSolicitud(solicitudId: number): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/solicitudes/${solicitudId}`);
  }
}
