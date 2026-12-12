import { GrupoResumen } from "./grupo";
import { ProductoResponse, UnidadMedida } from "./producto";

/** COMPRA es la compra habitual; EVENTO, algo puntual con fecha opcional (una barbacoa, un cumpleaños). */
export type TipoLista = 'COMPRA' | 'EVENTO';

/**
 * Respuesta de GET, POST y PUT /api/grupos/{grupoId}/listas: la lista con el recuento de sus productos
 * y si el usuario de la sesión la tiene anclada en su inicio.
 */
export interface ListaResponse {
    listaId: number;
    grupoId: number;
    nombre: string;
    descripcion: string | null;
    tipo: TipoLista;
    fechaEvento: string | null;   // "AAAA-MM-DD", solo en eventos
    fechaCreacion: string;        // ISO datetime
    productosTotales: number;
    productosPendientes: number;
    anclada: boolean;
}

/** Cuerpo para crear o editar una lista. La API ignora la fecha si el tipo no es EVENTO. */
export interface ListaRequest {
    nombre: string;
    descripcion: string | null;
    tipo: TipoLista;
    fechaEvento: string | null;
}

export interface ListaDto {
    listaId: number;
    nombre: string;
    descripcion?: string;
    fechaCreacion: string;
    grupo?: GrupoResumen;        // referencia al grupo (resumen)
    productos?: ProductoResponse[];   // pendientes primero, luego los comprados
}

export interface ListaResumen {
    listaId: number;
    nombre: string;
}

/** Producto pendiente que se enseña en la vista previa de una lista del inicio. */
export interface ProductoVistaPrevia {
    productoId: number;
    nombre: string;
    cantidad: number | null;
    unidad: UnidadMedida | null;
}

/**
 * Respuesta de GET /api/inicio/listas: primero las ancladas por el usuario y después las de actividad
 * más reciente, de todos sus grupos, con los primeros productos que quedan por comprar.
 */
export interface ListaInicio {
    listaId: number;
    grupoId: number;
    nombreGrupo: string;
    nombre: string;
    tipo: TipoLista;
    fechaEvento: string | null;   // "AAAA-MM-DD", solo en eventos
    productosTotales: number;
    productosPendientes: number;
    anclada: boolean;
    vistaPrevia: ProductoVistaPrevia[];   // como mucho 4, por orden de llegada
}
