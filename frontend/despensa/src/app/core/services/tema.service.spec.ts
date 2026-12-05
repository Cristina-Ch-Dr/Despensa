import { TestBed } from '@angular/core/testing';
import { TemaService } from './tema.service';

const CLAVE = 'despensa_tema';

function crearServicio(): TemaService {
  return TestBed.inject(TemaService);
}

describe('TemaService', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  it('sigue al sistema si no hay nada guardado', () => {
    const tema = crearServicio();

    expect(tema.preferencia()).toBe('sistema');
    expect(document.documentElement.hasAttribute('data-theme')).toBe(false);
  });

  it('recupera y aplica el tema guardado', () => {
    localStorage.setItem(CLAVE, 'oscuro');

    const tema = crearServicio();

    expect(tema.preferencia()).toBe('oscuro');
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
  });

  it('ignora valores guardados que no conoce', () => {
    localStorage.setItem(CLAVE, 'morado');

    expect(crearServicio().preferencia()).toBe('sistema');
  });

  it('cambia a claro u oscuro, lo aplica y lo recuerda', () => {
    const tema = crearServicio();

    tema.cambiar('claro');
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
    expect(localStorage.getItem(CLAVE)).toBe('claro');

    tema.cambiar('oscuro');
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(localStorage.getItem(CLAVE)).toBe('oscuro');
  });

  it('al volver a "sistema" quita el tema fijado y lo olvida', () => {
    localStorage.setItem(CLAVE, 'oscuro');
    const tema = crearServicio();

    tema.cambiar('sistema');

    expect(tema.preferencia()).toBe('sistema');
    expect(document.documentElement.hasAttribute('data-theme')).toBe(false);
    expect(localStorage.getItem(CLAVE)).toBeNull();
  });
});
