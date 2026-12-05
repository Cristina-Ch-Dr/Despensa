import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { AuthService } from '../../services/auth.service';
import { AppLayout } from './app-layout';

describe('AppLayout', () => {
  let fixture: ComponentFixture<AppLayout>;
  let elemento: HTMLElement;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [AppLayout],
      providers: [provideRouter([]), provideHttpClient()],
    }).compileComponents();
    fixture = TestBed.createComponent(AppLayout);
    elemento = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  });

  afterEach(() => localStorage.clear());

  it('muestra la navegación principal con Inicio, Grupos y Amigos', () => {
    const nav = elemento.querySelector('nav[aria-label="Navegación principal"]');
    const enlaces = Array.from(nav?.querySelectorAll('a') ?? []).map((a) => a.textContent?.trim());

    expect(enlaces).toEqual(['Inicio', 'Grupos', 'Amigos']);
  });

  it('incluye el selector de tema en la cabecera', () => {
    expect(elemento.querySelector('.app-banner app-selector-tema')).not.toBeNull();
  });

  it('cierra la sesión desde la cabecera (móvil) y desde la barra lateral', async () => {
    const auth = TestBed.inject(AuthService);
    const router = TestBed.inject(Router);
    const logout = vi.spyOn(auth, 'logout');
    const navegar = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    elemento.querySelector<HTMLButtonElement>('.app-banner__logout')!.click();
    elemento.querySelector<HTMLButtonElement>('.app-nav__logout')!.click();

    expect(logout).toHaveBeenCalledTimes(2);
    expect(navegar).toHaveBeenCalledWith('/login');
  });
});
