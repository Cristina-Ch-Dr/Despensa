import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';
import { AuthResponse, AuthService } from '../services/auth.service';
import { authGuard, invitadoGuard } from './auth.guards';
import { authInterceptor } from './auth.interceptor';

const SESSION_KEY = 'despensa_sesion';

function sesion(expiraEnMs: number): AuthResponse {
  return {
    token: 'jwt-de-prueba',
    expiraEn: new Date(Date.now() + expiraEnMs).toISOString(),
    usuario: { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' },
  };
}

function configurar(sesionGuardada: AuthResponse | null = null): void {
  localStorage.clear();
  if (sesionGuardada) {
    localStorage.setItem(SESSION_KEY, JSON.stringify(sesionGuardada));
  }
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      provideHttpClient(withInterceptors([authInterceptor])),
      provideHttpClientTesting(),
    ],
  });
}

describe('Autenticación', () => {
  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
    localStorage.clear();
  });

  describe('AuthService', () => {
    it('recupera una sesión guardada que no ha caducado', () => {
      configurar(sesion(60_000));
      const authService = TestBed.inject(AuthService);

      expect(authService.estaAutenticado()).toBe(true);
      expect(authService.usuario()?.email).toBe('ana@example.com');
    });

    it('descarta una sesión guardada caducada', () => {
      configurar(sesion(-60_000));
      const authService = TestBed.inject(AuthService);

      expect(authService.estaAutenticado()).toBe(false);
      expect(localStorage.getItem(SESSION_KEY)).toBeNull();
    });

    it('guarda la sesión al iniciar sesión y la borra al cerrarla', () => {
      configurar();
      const authService = TestBed.inject(AuthService);

      authService.login({ email: 'ana@example.com', password: 'secreta1' }).subscribe();
      TestBed.inject(HttpTestingController).expectOne('/api/auth/login').flush(sesion(60_000));

      expect(authService.token()).toBe('jwt-de-prueba');
      expect(localStorage.getItem(SESSION_KEY)).not.toBeNull();

      authService.logout();
      expect(authService.estaAutenticado()).toBe(false);
      expect(localStorage.getItem(SESSION_KEY)).toBeNull();
    });
  });

  describe('authInterceptor', () => {
    it('añade el token Bearer a las peticiones de la API', () => {
      configurar(sesion(60_000));

      TestBed.inject(HttpClient).get('/api/amigos').subscribe();
      const peticion = TestBed.inject(HttpTestingController).expectOne('/api/amigos');

      expect(peticion.request.headers.get('Authorization')).toBe('Bearer jwt-de-prueba');
      peticion.flush([]);
    });

    it('no envía el token a los endpoints de login/registro', () => {
      configurar(sesion(60_000));

      TestBed.inject(HttpClient).post('/api/auth/login', {}).subscribe();
      const peticion = TestBed.inject(HttpTestingController).expectOne('/api/auth/login');

      expect(peticion.request.headers.has('Authorization')).toBe(false);
      peticion.flush(sesion(60_000));
    });

    it('cierra la sesión y lleva al login cuando la API responde 401', () => {
      configurar(sesion(60_000));
      const router = TestBed.inject(Router);
      const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

      TestBed.inject(HttpClient)
        .get('/api/amigos')
        .subscribe({ error: () => undefined });
      TestBed.inject(HttpTestingController)
        .expectOne('/api/amigos')
        .flush(null, { status: 401, statusText: 'Unauthorized' });

      expect(TestBed.inject(AuthService).estaAutenticado()).toBe(false);
      expect(navigateSpy).toHaveBeenCalledWith(['/login'], { queryParams: { sesion: 'caducada' } });
    });
  });

  describe('guards', () => {
    const ejecutar = (guard: typeof authGuard) =>
      TestBed.runInInjectionContext(() =>
        guard({ path: '' }, [], {} as Parameters<typeof authGuard>[2]),
      );

    it('authGuard deja pasar con sesión y redirige al login sin ella', () => {
      configurar(sesion(60_000));
      expect(ejecutar(authGuard)).toBe(true);

      TestBed.inject(AuthService).logout();
      const resultado = ejecutar(authGuard) as UrlTree;
      expect(TestBed.inject(Router).serializeUrl(resultado)).toBe('/login');
    });

    it('invitadoGuard manda a /app a quien ya tiene sesión', () => {
      configurar(sesion(60_000));
      const resultado = ejecutar(invitadoGuard) as UrlTree;
      expect(TestBed.inject(Router).serializeUrl(resultado)).toBe('/app');
    });
  });
});
