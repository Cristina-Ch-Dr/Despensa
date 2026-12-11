import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TemaService } from '../../services/tema.service';
import { SelectorTema } from './selector-tema';

describe('SelectorTema', () => {
  let fixture: ComponentFixture<SelectorTema>;
  let elemento: HTMLElement;

  beforeEach(async () => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    await TestBed.configureTestingModule({ imports: [SelectorTema] }).compileComponents();
    fixture = TestBed.createComponent(SelectorTema);
    elemento = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  function radio(valor: string): HTMLInputElement {
    return elemento.querySelector<HTMLInputElement>(`input[value="${valor}"]`)!;
  }

  it('muestra las tres opciones con nombre accesible y marca "Sistema" por defecto', () => {
    const etiquetas = Array.from(elemento.querySelectorAll('label')).map((label) => label.textContent?.trim());

    expect(etiquetas).toEqual(['Claro', 'Oscuro', 'Sistema']);
    expect(elemento.querySelector('legend')?.textContent).toContain('Tema');
    expect(radio('sistema').checked).toBe(true);
  });

  it('usa los iconos del catálogo para cada opción', () => {
    const iconos = Array.from(elemento.querySelectorAll('label .icono')).map((icono) => icono.className);

    expect(iconos[0]).toContain('icono--light-mode');
    expect(iconos[1]).toContain('icono--dark-mode');
    expect(iconos[2]).toContain('icono--contrast');
  });

  it('cambia el tema al elegir una opción', async () => {
    radio('oscuro').click();
    await fixture.whenStable();

    expect(TestBed.inject(TemaService).preferencia()).toBe('oscuro');
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(radio('oscuro').checked).toBe(true);
  });
});
