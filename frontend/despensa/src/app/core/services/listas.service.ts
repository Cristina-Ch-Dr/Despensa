import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ListaRequest, ListaResponse } from '../models/lista';

/** Listas de un grupo. Cualquier miembro puede crearlas, editarlas y borrarlas. */
@Injectable({ providedIn: 'root' })
export class ListasService {
  private readonly http = inject(HttpClient);

  /** Primero los próximos eventos por fecha; después el resto, de la más reciente a la más antigua. */
  listarListas(grupoId: number): Observable<ListaResponse[]> {
    return this.http.get<ListaResponse[]>(this.url(grupoId));
  }

  /** Una lista del grupo con el recuento de sus productos. */
  obtenerLista(grupoId: number, listaId: number): Observable<ListaResponse> {
    return this.http.get<ListaResponse>(`${this.url(grupoId)}/${listaId}`);
  }

  crearLista(grupoId: number, request: ListaRequest): Observable<ListaResponse> {
    return this.http.post<ListaResponse>(this.url(grupoId), request);
  }

  editarLista(grupoId: number, listaId: number, request: ListaRequest): Observable<ListaResponse> {
    return this.http.put<ListaResponse>(`${this.url(grupoId)}/${listaId}`, request);
  }

  /** Borra la lista junto con sus productos. */
  borrarLista(grupoId: number, listaId: number): Observable<void> {
    return this.http.delete<void>(`${this.url(grupoId)}/${listaId}`);
  }

  /** Ancla la lista en el inicio del usuario. Es personal: el resto del grupo no lo ve. Repetirlo no cambia nada. */
  anclarLista(grupoId: number, listaId: number): Observable<void> {
    return this.http.put<void>(`${this.url(grupoId)}/${listaId}/anclaje`, null);
  }

  /** Quita la lista del inicio del usuario. Repetirlo no cambia nada. */
  desanclarLista(grupoId: number, listaId: number): Observable<void> {
    return this.http.delete<void>(`${this.url(grupoId)}/${listaId}/anclaje`);
  }

  private url(grupoId: number): string {
    return `${environment.apiUrl}/grupos/${grupoId}/listas`;
  }
}
