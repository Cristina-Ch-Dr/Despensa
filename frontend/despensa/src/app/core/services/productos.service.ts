import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ProductoRequest, ProductoResponse, SugerenciaProducto } from '../models/producto';

/** Productos de una lista de un grupo. Cualquier miembro del grupo puede verlos y añadirlos. */
@Injectable({ providedIn: 'root' })
export class ProductosService {
  private readonly http = inject(HttpClient);

  /** Primero lo pendiente de comprar y después lo comprado; dentro de cada bloque, por orden de llegada. */
  listarProductos(grupoId: number, listaId: number): Observable<ProductoResponse[]> {
    return this.http.get<ProductoResponse[]>(this.url(grupoId, listaId));
  }

  /** La API responde 409 si ya hay un producto con ese nombre por comprar en la lista. */
  anadirProducto(grupoId: number, listaId: number, request: ProductoRequest): Observable<ProductoResponse> {
    return this.http.post<ProductoResponse>(this.url(grupoId, listaId), request);
  }

  /**
   * Nombres que encajan con lo escrito: primero lo que el grupo ya ha apuntado alguna vez y después
   * productos comunes. No distingue tildes ni mayúsculas y no propone lo que ya está por comprar en la lista.
   */
  sugerirProductos(grupoId: number, listaId: number, texto: string): Observable<SugerenciaProducto[]> {
    const params = new HttpParams().set('texto', texto);
    return this.http.get<SugerenciaProducto[]>(`${this.url(grupoId, listaId)}/sugerencias`, { params });
  }

  private url(grupoId: number, listaId: number): string {
    return `${environment.apiUrl}/grupos/${grupoId}/listas/${listaId}/productos`;
  }
}
