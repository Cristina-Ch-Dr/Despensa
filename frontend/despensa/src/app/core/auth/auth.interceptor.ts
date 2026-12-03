import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../services/auth.service';

const AUTH_URL = `${environment.apiUrl}/auth/`;

/**
 * Añade el JWT a las peticiones a nuestra API y, si la API responde 401 (token caducado
 * o inválido), cierra la sesión y lleva al login.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  const esApi = request.url.startsWith(environment.apiUrl);
  const esAuth = request.url.startsWith(AUTH_URL);
  const token = authService.token();

  const peticion =
    esApi && !esAuth && token
      ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : request;

  return next(peticion).pipe(
    catchError((error: unknown) => {
      if (esApi && !esAuth && error instanceof HttpErrorResponse && error.status === 401) {
        authService.logout();
        void router.navigate(['/login'], { queryParams: { sesion: 'caducada' } });
      }
      return throwError(() => error);
    }),
  );
};
