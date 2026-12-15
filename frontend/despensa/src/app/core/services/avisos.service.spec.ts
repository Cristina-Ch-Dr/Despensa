import { TestBed } from '@angular/core/testing';
import { AvisosService } from './avisos.service';

describe('AvisosService', () => {
  let avisos: AvisosService;

  beforeEach(() => {
    vi.useFakeTimers();
    avisos = TestBed.inject(AvisosService);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  function mensajes(): string[] {
    return avisos.avisos().map((aviso) => aviso.mensaje);
  }

  it('muestra el aviso y lo quita solo pasado su tiempo', () => {
    avisos.mostrar('Lista anclada.');
    expect(mensajes()).toEqual(['Lista anclada.']);

    vi.advanceTimersByTime(AvisosService.DURACION - 1);
    expect(mensajes()).toEqual(['Lista anclada.']);

    vi.advanceTimersByTime(1);
    expect(mensajes()).toEqual([]);
  });

  it('se puede cerrar antes de tiempo', () => {
    avisos.mostrar('Producto añadido.');
    avisos.cerrar(avisos.avisos()[0].id);

    expect(mensajes()).toEqual([]);
  });

  it('para la cuenta atrás mientras está en pausa y sigue con el tiempo que le quedaba', () => {
    avisos.mostrar('Producto añadido.');
    const id = avisos.avisos()[0].id;

    vi.advanceTimersByTime(3000);
    avisos.pausar(id);
    vi.advanceTimersByTime(10_000);
    expect(mensajes()).toEqual(['Producto añadido.']);

    avisos.reanudar(id);
    vi.advanceTimersByTime(999);
    expect(mensajes()).toEqual(['Producto añadido.']);
    vi.advanceTimersByTime(1);
    expect(mensajes()).toEqual([]);
  });

  it('no apila dos avisos iguales: renueva el que ya había', () => {
    avisos.mostrar('Producto añadido.');
    vi.advanceTimersByTime(3000);
    avisos.mostrar('Producto añadido.');

    expect(mensajes()).toEqual(['Producto añadido.']);
    vi.advanceTimersByTime(3000);
    expect(mensajes()).toEqual(['Producto añadido.']);
  });

  it('deja como mucho tres a la vez, quitando el más antiguo', () => {
    ['Uno', 'Dos', 'Tres', 'Cuatro'].forEach((mensaje) => avisos.mostrar(mensaje));

    expect(mensajes()).toEqual(['Dos', 'Tres', 'Cuatro']);
  });
});
