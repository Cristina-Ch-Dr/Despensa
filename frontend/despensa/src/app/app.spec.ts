import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';

describe('App', () => {
  beforeEach(async () => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([])],
    })
      .compileComponents();
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  // El componente raíz solo tiene el router-outlet: la marca se pinta en cada pantalla (login, registro, layout).
  it('aplica el tema guardado al arrancar, también fuera del layout', () => {
    localStorage.setItem('despensa_tema', 'oscuro');

    TestBed.createComponent(App);

    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
  });
});
