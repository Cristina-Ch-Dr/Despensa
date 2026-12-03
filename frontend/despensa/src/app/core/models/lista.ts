import { GrupoResumen } from "./grupo";
import { ProductoDto } from "./producto";

export interface ListaDto {
    listaId: number;
    nombre: string;
    descripcion?: string;
    fechaCreacion: string;
    grupo?: GrupoResumen;        // referencia al grupo (resumen)
    productos?: ProductoDto[];   // pendientes primero, luego los comprados
}

export interface ListaResumen {
    listaId: number;
    nombre: string;
}

