import { UsuarioResumen } from "./usuario";

export type UnidadMedida = "UNIDADES" | "KG" | "G" | "L" | "ML" | "PAQUETES";

// Producto apuntado en una lista de la compra (pertenece a una sola lista)
export interface ProductoDto {
    productoId: number;
    nombre: string;
    cantidad?: number;
    unidad?: UnidadMedida;
    nota?: string;
    comprado: boolean;
    creadoPor: UsuarioResumen;
    compradoPor?: UsuarioResumen; // solo si está comprado
    fechaCreacion: string;        // ISO datetime
    fechaCompra?: string;         // ISO datetime, solo si está comprado
}
