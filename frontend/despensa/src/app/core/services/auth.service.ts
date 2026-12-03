import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  nombre: string;
  apellidos: string;
  email: string;
  password: string;
}

export interface UsuarioSesion {
  usuarioId: number;
  nombre: string;
  apellidos: string;
  email: string;
}

/** Respuesta de /api/auth/login y /api/auth/register. */
export interface AuthResponse {
  token: string;
  /** Fecha ISO-8601 en la que caduca el token. */
  expiraEn: string;
  usuario: UsuarioSesion;
}

/**
 * Gestiona la sesión del usuario. El JWT se guarda en localStorage para que la sesión
 * sobreviva al cerrar el navegador (las sesiones duran lo que indique el backend, 30 días por defecto).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private static readonly SESSION_KEY = 'despensa_sesion';

  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/auth`;
  private readonly sesion = signal<AuthResponse | null>(AuthService.leerSesionGuardada());

  readonly token = computed(() => this.sesion()?.token ?? null);
  readonly usuario = computed(() => this.sesion()?.usuario ?? null);

  login(credentials: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/login`, credentials)
      .pipe(tap((response) => this.guardarSesion(response)));
  }

  register(data: RegisterRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/register`, data)
      .pipe(tap((response) => this.guardarSesion(response)));
  }

  /** Hay sesión y el token aún no ha caducado. */
  estaAutenticado(): boolean {
    const sesion = this.sesion();
    if (sesion === null) {
      return false;
    }
    if (AuthService.haCaducado(sesion)) {
      this.logout();
      return false;
    }
    return true;
  }

  logout(): void {
    try {
      localStorage.removeItem(AuthService.SESSION_KEY);
    } catch {
      // Almacenamiento no disponible: basta con limpiar el estado en memoria.
    }
    this.sesion.set(null);
  }

  private guardarSesion(sesion: AuthResponse): void {
    try {
      localStorage.setItem(AuthService.SESSION_KEY, JSON.stringify(sesion));
    } catch {
      // Sin almacenamiento la sesión dura solo mientras la pestaña esté abierta.
    }
    this.sesion.set(sesion);
  }

  private static leerSesionGuardada(): AuthResponse | null {
    try {
      const guardada = localStorage.getItem(AuthService.SESSION_KEY);
      if (guardada === null) {
        return null;
      }
      const sesion = JSON.parse(guardada) as Partial<AuthResponse>;
      if (
        typeof sesion.token !== 'string' ||
        typeof sesion.expiraEn !== 'string' ||
        typeof sesion.usuario?.usuarioId !== 'number' ||
        AuthService.haCaducado(sesion as AuthResponse)
      ) {
        localStorage.removeItem(AuthService.SESSION_KEY);
        return null;
      }
      return sesion as AuthResponse;
    } catch {
      return null;
    }
  }

  private static haCaducado(sesion: AuthResponse): boolean {
    const expiraEn = Date.parse(sesion.expiraEn);
    return Number.isNaN(expiraEn) || expiraEn <= Date.now();
  }
}
