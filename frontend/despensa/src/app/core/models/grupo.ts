/** Miembro de un grupo tal y como lo devuelve /api/grupos. */
export interface MiembroGrupo {
    usuarioId: number;
    nombre: string;
    apellidos: string;
    email: string;
}

/** Respuesta de GET y POST /api/grupos. */
export interface GrupoResponse {
    grupoId: number;
    nombre: string;
    descripcion: string | null;
    fechaCreacion: string; // ISO datetime
    miembros: MiembroGrupo[];   // ordenados por nombre
    numeroListas: number;
}

export interface CrearGrupoRequest {
    nombre: string;
    descripcion: string | null;
}

export interface GrupoResumen {
    grupoId: number;
    nombre: string;
}
