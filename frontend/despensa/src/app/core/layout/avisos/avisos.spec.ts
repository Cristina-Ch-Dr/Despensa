import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AvisosService } from '../../services/avisos.service';
import { Avisos } from './avisos';

describe('Avisos', () => {
  let fixture: ComponentFixture<Avisos>;
  let avisos: AvisosService;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [Avisos] }).compileComponents();
    fixture = TestBed.createComponent(Avisos);
    avisos = TestBed.inject(AvisosService);
    await fixture.whenStable();
  });

  function elemento(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  it('tiene la región viva vacía desde el principio para que se anuncien los avisos nuevos', () => {
    const region = elemento().querySelector('[role="status"]');

    expect(region).not.toBeNull();
    expect(region?.textContent?.trim()).toBe('');
    expect(elemento().querySelectorAll('.aviso').length).toBe(0);
  });

  it('pinta cada aviso y lo anuncia en la región viva', async () => {
    avisos.mostrar('"Compra semanal" anclada en tu inicio.');
    await fixture.whenStable();

    expect(elemento().querySelector('.aviso__mensaje')?.textContent).toBe(
      '"Compra semanal" anclada en tu inicio.',
    );
    expect(elemento().querySelector('[role="status"]')?.textContent).toContain(
      '"Compra semanal" anclada en tu inicio.',
    );
  });

  it('se cierra con su botón', async () => {
    avisos.mostrar('"Café" añadido a la lista.');
    await fixture.whenStable();

    (elemento().querySelector('[aria-label="Cerrar aviso"]') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(avisos.avisos()).toEqual([]);
    expect(elemento().querySelectorAll('.aviso').length).toBe(0);
  });

  it('para la cuenta atrás con el ratón o el foco encima', async () => {
    avisos.mostrar('Lista creada.');
    await fixture.whenStable();
    const pausar = vi.spyOn(avisos, 'pausar');
    const reanudar = vi.spyOn(avisos, 'reanudar');
    const aviso = elemento().querySelector('.aviso') as HTMLElement;

    aviso.dispatchEvent(new MouseEvent('mouseenter'));
    aviso.dispatchEvent(new MouseEvent('mouseleave'));
    aviso.dispatchEvent(new FocusEvent('focusin', { bubbles: true }));

    expect(pausar).toHaveBeenCalledTimes(2);
    expect(reanudar).toHaveBeenCalledTimes(1);
  });
});
