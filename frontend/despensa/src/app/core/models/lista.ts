import { GrupoResumen } from "./grupo";
import { ProductoResponse } from "./producto";

/** COMPRA es la compra habitual; EVENTO, algo puntual con fecha opcional (una barbacoa, un cumpleaños). */
export type TipoLista = 'COMPRA' | 'EVENTO';

/** Respuesta de GET, POST y PUT /api/grupos/{grupoId}/listas: la lista con el recuento de sus productos. */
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
