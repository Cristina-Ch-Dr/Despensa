import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { GrupoResponse } from '../../core/models/grupo';
import { ListaInicio } from '../../core/models/lista';
import { AuthService } from '../../core/services/auth.service';
import { AvisosService } from '../../core/services/avisos.service';
import { Home } from './home';

const casa: GrupoResponse = {
  grupoId: 7,
  nombre: 'Casa',
  descripcion: null,
  fechaCreacion: '2026-12-01T10:00:00',
  miembros: [
    { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' },
    { usuarioId: 2, nombre: 'Bea', apellidos: 'Martín', email: 'bea@example.com' },
    { usuarioId: 3, nombre: 'Carlos', apellidos: 'Ruiz', email: 'carlos@example.com' },
    { usuarioId: 4, nombre: 'Dani', apellidos: 'Sanz', email: 'dani@example.com' },
  ],
  numeroListas: 2,
};

function lista(datos: Partial<ListaInicio>): ListaInicio {
  return {
    listaId: 1,
    grupoId: 7,
    nombreGrupo: 'Casa',
    nombre: 'Compra semanal',
    tipo: 'COMPRA',
    fechaEvento: null,
    productosTotales: 0,
    productosPendientes: 0,
    anclada: false,
    vistaPrevia: [],
    ...datos,
  };
}

const compraSemanal = lista({
  listaId: 1,
  nombre: 'Compra semanal',
  productosTotales: 7,
  productosPendientes: 6,
  vistaPrevia: [
    { productoId: 11, nombre: 'Leche', cantidad: 2, unidad: 'L' },
    { productoId: 12, nombre: 'Pan', cantidad: null, unidad: null },
    { productoId: 13, nombre: 'Huevos', cantidad: 12, unidad: 'UNIDADES' },
    { productoId: 14, nombre: 'Tomates', cantidad: 1, unidad: 'KG' },
  ],
});
const barbacoa = lista({ listaId: 2, grupoId: 9, nombreGrupo: 'Piso', nombre: 'Barbacoa', tipo: 'EVENTO', anclada: true });

describe('Home', () => {
  let fixture: ComponentFixture<Home>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Home],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AuthService, useValue: { usuario: () => ({ usuarioId: 1, nombre: 'Ana' }) } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Home);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  async function cargar(listas: ListaInicio[], grupos: GrupoResponse[] = [casa]): Promise<void> {
    http.expectOne('/api/inicio/listas').flush(listas);
    http.expectOne('/api/grupos').flush(grupos);
    await fixture.whenStable();
  }

  function elemento(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function texto(): string {
    return elemento().textContent ?? '';
  }

  /** Mensajes de los avisos tipo toast que hay en pantalla (los pinta <app-avisos>, en la raíz). */
  function avisosVisibles(): string[] {
    return TestBed.inject(AvisosService).avisos().map((aviso) => aviso.mensaje);
  }

  it('saluda por el nombre y separa las listas ancladas de las recientes', async () => {
    await cargar([barbacoa, compraSemanal]);

    expect(texto()).toContain('Hola, Ana');
    const bloques = [...elemento().querySelectorAll('.home-lists')];
    expect(bloques.length).toBe(2);
    expect(bloques[0].querySelector('.home-list h3')?.textContent?.trim()).toBe('Barbacoa');
    expect(bloques[1].querySelector('.home-list h3')?.textContent?.trim()).toBe('Compra semanal');
    expect(texto()).toContain('Ancladas');
    expect(texto()).toContain('Con movimiento reciente');
  });

  it('enseña el grupo, la vista previa con cantidades y cuántos pendientes quedan fuera', async () => {
    await cargar([compraSemanal]);

    const tarjeta = elemento().querySelector('.home-list') as HTMLElement;
    expect(tarjeta.textContent).toContain('Casa');
    expect([...tarjeta.querySelectorAll('.preview__name')].map((n) => n.textContent)).toEqual(['Leche', 'Pan', 'Huevos', 'Tomates']);
    expect([...tarjeta.querySelectorAll('.preview__qty')].map((n) => n.textContent)).toEqual(['2 L', '12 uds.', '1 kg']);
    expect(tarjeta.textContent).toContain('y 2 más');
    expect(tarjeta.textContent).toContain('6 por comprar de 7');
    expect(tarjeta.querySelector('a')?.getAttribute('href')).toBe('/app/grupos/7/listas/1');
  });

  it('distingue una lista con todo comprado de una vacía', async () => {
    await cargar([
      lista({ listaId: 1, nombre: 'Limpieza', productosTotales: 3, productosPendientes: 0 }),
      lista({ listaId: 2, nombre: 'Desayuno' }),
    ]);

    const tarjetas = [...elemento().querySelectorAll('.home-list')];
    expect(tarjetas[0].querySelector('.preview__empty')?.textContent).toContain('Todo comprado');
    expect(tarjetas[1].querySelector('.preview__empty')?.textContent).toContain('Aún no hay nada apuntado');
  });

  it('muestra los grupos en pequeño, con un máximo de avatares y enlace a cada grupo', async () => {
    await cargar([compraSemanal]);

    const grupo = elemento().querySelector('.group-tile') as HTMLElement;
    expect(grupo.querySelector('h3 a')?.getAttribute('href')).toBe('/app/grupos/7');
    expect(grupo.textContent).toContain('2 listas · 4 miembros');
    expect(grupo.querySelectorAll('.avatar').length).toBe(4);
    expect(grupo.querySelector('.avatar--more')?.textContent).toBe('+1');
  });

  it('ancla una lista reciente y vuelve a pedir el orden a la API', async () => {
    await cargar([barbacoa, compraSemanal]);

    (elemento().querySelector('[aria-label="Anclar Compra semanal en el inicio"]') as HTMLButtonElement).click();
    http.expectOne({ method: 'PUT', url: '/api/grupos/7/listas/1/anclaje' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    expect(avisosVisibles()).toContain('"Compra semanal" anclada en tu inicio.');

    http.expectOne('/api/inicio/listas').flush([{ ...compraSemanal, anclada: true }, barbacoa]);
    await fixture.whenStable();
    const ancladas = elemento().querySelectorAll('.home-lists')[0];
    expect([...ancladas.querySelectorAll('h3')].map((h) => h.textContent?.trim())).toEqual(['Compra semanal', 'Barbacoa']);
    expect(elemento().querySelectorAll('.home-lists').length).toBe(1);
  });

  it('desancla con el grupo de la propia lista y avisa si falla', async () => {
    await cargar([barbacoa]);

    (elemento().querySelector('[aria-label="Anclar Barbacoa en el inicio"]') as HTMLButtonElement).click();
    http.expectOne({ method: 'DELETE', url: '/api/grupos/9/listas/2/anclaje' }).flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(texto()).toContain('No hemos podido desanclar "Barbacoa"');
    expect(elemento().querySelector('[aria-pressed="true"]')).not.toBeNull();
  });

  it('sin grupos invita a crear uno', async () => {
    await cargar([], []);

    expect(texto()).toContain('Todavía no perteneces a ningún grupo');
    expect(elemento().querySelector('.home-empty a')?.getAttribute('href')).toBe('/app/grupos');
    expect(elemento().querySelector('.home-groups')).toBeNull();
  });

  it('con grupos pero sin listas lo explica', async () => {
    await cargar([]);

    expect(texto()).toContain('Tus grupos aún no tienen listas');
  });

  it('permite reintentar si falla la carga', async () => {
    http.expectOne('/api/inicio/listas').flush(null, { status: 500, statusText: 'Error' });
    http.expectOne('/api/grupos');
    await fixture.whenStable();
    expect(texto()).toContain('No hemos podido cargar tu inicio');

    ([...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === 'Reintentar') as HTMLButtonElement).click();
    await cargar([compraSemanal]);
    expect(elemento().querySelectorAll('.home-list').length).toBe(1);
  });
});
