import { UsuarioResumen } from "./usuario";

export type UnidadMedida = "UNIDADES" | "KG" | "G" | "L" | "ML" | "PAQUETES";

/** Un producto de una lista, tal y como lo devuelve /api/grupos/{grupoId}/listas/{listaId}/productos. */
export interface ProductoResponse {
    productoId: number;
    listaId: number;
    nombre: string;
    cantidad: number | null;
    unidad: UnidadMedida | null;      // solo si hay cantidad
    nota: string | null;
    comprado: boolean;
    creadoPor: UsuarioResumen;
    compradoPor: UsuarioResumen | null; // solo si está comprado
    fechaCreacion: string;            // ISO datetime
    fechaCompra: string | null;       // ISO datetime, solo si está comprado
}

/**
 * Cuerpo para añadir o editar un producto. Solo el nombre es obligatorio; la API ignora la unidad si no hay
 * cantidad y, con cantidad sin unidad, entiende que son unidades.
 */
export interface ProductoRequest {
    nombre: string;
    cantidad: number | null;
    unidad: UnidadMedida | null;
    nota: string | null;
}

/** De dónde sale una sugerencia: lo que el grupo ya ha apuntado antes o el catálogo de productos comunes. */
export type OrigenSugerencia = "HISTORIAL" | "CATALOGO";

/** Respuesta de GET /api/grupos/{grupoId}/listas/{listaId}/productos/sugerencias?texto=... */
export interface SugerenciaProducto {
    nombre: string;
    origen: OrigenSugerencia;
}
