import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CrearGrupoRequest, GrupoResponse } from '../models/grupo';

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
}
