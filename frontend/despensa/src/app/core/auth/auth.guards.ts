import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/** Solo deja entrar en la zona privada (/app) con una sesión válida. */
export const authGuard: CanMatchFn = () => {
  const authService = inject(AuthService);
  return authService.estaAutenticado() ? true : inject(Router).createUrlTree(['/login']);
};

/** Evita mostrar login/registro a quien ya tiene sesión iniciada. */
export const invitadoGuard: CanMatchFn = () => {
  const authService = inject(AuthService);
  return authService.estaAutenticado() ? inject(Router).createUrlTree(['/app']) : true;
};
