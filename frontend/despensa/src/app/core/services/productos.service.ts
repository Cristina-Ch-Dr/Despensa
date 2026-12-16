import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ProductoRequest, ProductoResponse, SugerenciaProducto } from '../models/producto';

/**
 * Productos de una lista de un grupo. Cualquier miembro del grupo puede verlos, añadirlos, marcarlos
 * como comprados, editarlos y quitarlos.
 */
@Injectable({ providedIn: 'root' })
export class ProductosService {
  private readonly http = inject(HttpClient);

  /** Primero lo pendiente, por orden de llegada, y después lo comprado, de lo último comprado a lo primero. */
  listarProductos(grupoId: number, listaId: number): Observable<ProductoResponse[]> {
    return this.http.get<ProductoResponse[]>(this.url(grupoId, listaId));
  }

  /** La API responde 409 si ya hay un producto con ese nombre por comprar en la lista. */
  anadirProducto(grupoId: number, listaId: number, request: ProductoRequest): Observable<ProductoResponse> {
    return this.http.post<ProductoResponse>(this.url(grupoId, listaId), request);
  }

  /** La API responde 409 si el producto sigue pendiente y ya hay otro por comprar con ese nombre. */
  editarProducto(grupoId: number, listaId: number, productoId: number, request: ProductoRequest): Observable<ProductoResponse> {
    return this.http.put<ProductoResponse>(`${this.url(grupoId, listaId)}/${productoId}`, request);
  }

  /** Guarda quién lo ha comprado y cuándo. Si ya estaba comprado, la API lo deja como estaba. */
  marcarComprado(grupoId: number, listaId: number, productoId: number): Observable<ProductoResponse> {
    return this.http.put<ProductoResponse>(`${this.url(grupoId, listaId)}/${productoId}/comprado`, null);
  }

  /** Lo devuelve a lo pendiente. 409 si mientras tanto se ha vuelto a apuntar otro con el mismo nombre. */
  desmarcarComprado(grupoId: number, listaId: number, productoId: number): Observable<ProductoResponse> {
    return this.http.delete<ProductoResponse>(`${this.url(grupoId, listaId)}/${productoId}/comprado`);
  }

  quitarProducto(grupoId: number, listaId: number, productoId: number): Observable<void> {
    return this.http.delete<void>(`${this.url(grupoId, listaId)}/${productoId}`);
  }

  /** Quita de una vez todo lo ya comprado de la lista. */
  vaciarComprados(grupoId: number, listaId: number): Observable<void> {
    return this.http.delete<void>(`${this.url(grupoId, listaId)}/comprados`);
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
