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

/** Cuerpo de PUT /api/grupos/{grupoId}: mismas reglas que al crear. */
export type EditarGrupoRequest = CrearGrupoRequest;

/** Cuerpo de POST /api/grupos/{grupoId}/invitaciones. */
export interface InvitarAmigosRequest {
    amigosIds: number[];
}

export type EstadoInvitacionGrupo = 'PENDIENTE' | 'ACEPTADA' | 'RECHAZADA';

/** Invitación de un miembro a uno de sus amigos para unirse a un grupo. */
export interface InvitacionGrupoResponse {
    invitacionId: number;
    grupoId: number;
    nombreGrupo: string;
    invitante: MiembroGrupo;
    invitado: MiembroGrupo;
    estado: EstadoInvitacionGrupo;
    fechaCreacion: string; // ISO datetime
}

export interface GrupoResumen {
    grupoId: number;
    nombre: string;
}
