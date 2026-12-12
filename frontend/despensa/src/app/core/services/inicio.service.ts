import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ListaInicio } from '../models/lista';

/** Lo que se ve nada más entrar: las listas más a mano del usuario, de todos sus grupos. */
@Injectable({ providedIn: 'root' })
export class InicioService {
  private readonly http = inject(HttpClient);

  /** Primero las ancladas (la última anclada arriba) y después hasta 6 con actividad reciente. */
  listasDelInicio(): Observable<ListaInicio[]> {
    return this.http.get<ListaInicio[]>(`${environment.apiUrl}/inicio/listas`);
  }
}
