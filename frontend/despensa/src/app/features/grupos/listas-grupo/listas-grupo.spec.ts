import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { GrupoResponse } from '../../../core/models/grupo';
import { ListaResponse } from '../../../core/models/lista';
import { AvisosService } from '../../../core/services/avisos.service';
import { ListasGrupo } from './listas-grupo';

const casa: GrupoResponse = {
  grupoId: 7,
  nombre: 'Casa',
  descripcion: 'La compra de casa',
  fechaCreacion: '2026-12-01T10:00:00',
  miembros: [
    { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' },
    { usuarioId: 2, nombre: 'Bea', apellidos: 'Martín', email: 'bea@example.com' },
  ],
  numeroListas: 2,
};

/** Fecha local en formato "AAAA-MM-DD", a tantos días de hoy. */
function dentroDe(dias: number): string {
  const fecha = new Date();
  fecha.setDate(fecha.getDate() + dias);
  const mes = String(fecha.getMonth() + 1).padStart(2, '0');
  const dia = String(fecha.getDate()).padStart(2, '0');
  return `${fecha.getFullYear()}-${mes}-${dia}`;
}

function lista(datos: Partial<ListaResponse>): ListaResponse {
  return {
    listaId: 1,
    grupoId: 7,
    nombre: 'Compra semanal',
    descripcion: null,
    tipo: 'COMPRA',
    fechaEvento: null,
    fechaCreacion: '2026-12-02T10:00:00',
    productosTotales: 0,
    productosPendientes: 0,
    anclada: false,
    ...datos,
  };
}

describe('ListasGrupo', () => {
  let fixture: ComponentFixture<ListasGrupo>;
  let http: HttpTestingController;

  async function abrir(grupoId = '7'): Promise<void> {
    // jsdom no implementa los métodos del <dialog> modal.
    HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
      this.setAttribute('open', '');
    };
    HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
      this.removeAttribute('open');
      this.dispatchEvent(new Event('close'));
    };
    await TestBed.configureTestingModule({
      imports: [ListasGrupo],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ grupoId })) } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ListasGrupo);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  async function cargar(listas: ListaResponse[], grupo: GrupoResponse = casa): Promise<void> {
    http.expectOne('/api/grupos/7').flush(grupo);
    http.expectOne('/api/grupos/7/listas').flush(listas);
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

  it('muestra el grupo y sus listas con el tipo, la fecha y lo que queda por comprar', async () => {
    await abrir();
    await cargar([
      lista({ listaId: 2, nombre: 'Barbacoa', tipo: 'EVENTO', fechaEvento: dentroDe(1), productosTotales: 4, productosPendientes: 4 }),
      lista({ listaId: 1, nombre: 'Compra semanal', productosTotales: 5, productosPendientes: 2 }),
      lista({ listaId: 3, nombre: 'Limpieza', productosTotales: 3, productosPendientes: 0 }),
      lista({ listaId: 4, nombre: 'Desayuno' }),
    ]);

    expect(elemento().querySelector('h1')?.textContent).toBe('Casa');
    expect(texto()).toContain('2 miembros');
    const tarjetas = [...elemento().querySelectorAll('.list-card')];
    expect(tarjetas.map((t) => t.querySelector('h3')?.textContent)).toEqual(['Barbacoa', 'Compra semanal', 'Limpieza', 'Desayuno']);
    expect(tarjetas[0].classList).toContain('list-card--event');
    expect(tarjetas[0].textContent).toContain('Mañana');
    expect(tarjetas[1].textContent).toContain('2 por comprar de 5');
    expect(tarjetas[2].textContent).toContain('Todo comprado (3 productos)');
    expect(tarjetas[3].textContent).toContain('Sin productos todavía');
    expect((tarjetas[1].querySelector('.list-progress__bar span') as HTMLElement).style.width).toBe('60%');
  });

  it('cada tarjeta enlaza con la página de su lista', async () => {
    await abrir();
    await cargar([lista({ listaId: 3, nombre: 'Limpieza' })]);

    const enlace = elemento().querySelector<HTMLAnchorElement>('.list-card h3 a');
    expect(enlace?.getAttribute('href')).toBe('/app/grupos/7/listas/3');
    expect(enlace?.textContent).toBe('Limpieza');
  });

  it('tacha la fecha de los eventos que ya han pasado', async () => {
    await abrir();
    await cargar([lista({ nombre: 'Cumple', tipo: 'EVENTO', fechaEvento: dentroDe(-3) })]);

    expect(elemento().querySelector('.list-date--past')).not.toBeNull();
  });

  it('invita a crear la primera lista si el grupo no tiene ninguna', async () => {
    await abrir();
    await cargar([], { ...casa, numeroListas: 0 });

    expect(texto()).toContain('Este grupo aún no tiene listas');
  });

  it('crea una lista desde el diálogo, la añade y vuelve a pedir el orden a la API', async () => {
    await abrir();
    await cargar([lista({ listaId: 1 })]);

    (elemento().querySelector('.new-list-button') as HTMLButtonElement).click();
    await fixture.whenStable();
    const nombre = elemento().querySelector('#lista-nombre') as HTMLInputElement;
    nombre.value = 'Desayuno';
    nombre.dispatchEvent(new Event('input'));
    elemento().querySelector('form')!.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));

    const creada = lista({ listaId: 5, nombre: 'Desayuno' });
    http.expectOne({ method: 'POST', url: '/api/grupos/7/listas' }).flush(creada);
    await fixture.whenStable();
    expect(avisosVisibles()).toContain('Lista "Desayuno" creada.');
    expect(elemento().querySelectorAll('.list-card').length).toBe(2);
    expect(elemento().querySelector('dialog')).toBeNull();

    http.expectOne({ method: 'GET', url: '/api/grupos/7/listas' }).flush([creada, lista({ listaId: 1 })]);
    await fixture.whenStable();
    expect(elemento().querySelectorAll('.list-card').length).toBe(2);
  });

  it('quita la lista borrada', async () => {
    await abrir();
    await cargar([lista({ listaId: 1, nombre: 'Compra semanal' }), lista({ listaId: 2, nombre: 'Limpieza' })]);

    (elemento().querySelector('[aria-label="Editar la lista Limpieza"]') as HTMLButtonElement).click();
    await fixture.whenStable();
    const botones = () => [...elemento().querySelectorAll('dialog button')] as HTMLButtonElement[];
    botones().find((b) => b.textContent?.trim() === 'Borrar lista')!.click();
    await fixture.whenStable();
    botones().find((b) => b.textContent?.trim() === 'Sí, borrar')!.click();
    http.expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/2' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();

    expect(avisosVisibles()).toContain('Lista "Limpieza" borrada.');
    expect([...elemento().querySelectorAll('.list-card h3')].map((h) => h.textContent)).toEqual(['Compra semanal']);
  });

  it('si no es miembro del grupo explica que no tiene acceso y ofrece volver', async () => {
    await abrir();
    http.expectOne('/api/grupos/7').flush(null, { status: 403, statusText: 'Forbidden' });
    // Las dos peticiones van juntas: al fallar una, la otra se cancela.
    expect(http.expectOne('/api/grupos/7/listas').cancelled).toBe(true);
    await fixture.whenStable();

    expect(texto()).toContain('Este grupo no existe o ya no formas parte de él.');
    expect(texto()).toContain('Volver a mis grupos');
    expect(texto()).not.toContain('Reintentar');
  });

  it('permite reintentar si falla la carga por otro motivo', async () => {
    await abrir();
    http.expectOne('/api/grupos/7').flush(null, { status: 500, statusText: 'Error' });
    http.expectOne('/api/grupos/7/listas');
    await fixture.whenStable();
    expect(texto()).toContain('No hemos podido cargar las listas del grupo');

    ([...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === 'Reintentar') as HTMLButtonElement).click();
    await cargar([]);
    expect(texto()).toContain('Este grupo aún no tiene listas');
  });

  it('no pide nada a la API si el id del grupo no es válido', async () => {
    await abrir('abc');
    await fixture.whenStable();

    expect(texto()).toContain('Este grupo no existe o ya no formas parte de él.');
  });

  it('ancla una lista en el inicio y la desancla, marcando el botón como pulsado', async () => {
    await abrir();
    await cargar([lista({ listaId: 1, nombre: 'Compra semanal' })]);
    const boton = () => elemento().querySelector('[aria-label="Anclar Compra semanal en el inicio"]') as HTMLButtonElement;
    expect(boton().getAttribute('aria-pressed')).toBe('false');

    boton().click();
    await fixture.whenStable();
    expect(boton().getAttribute('aria-pressed')).toBe('true');
    expect(boton().getAttribute('aria-busy')).toBe('true');
    // Mientras se guarda, otro clic no manda una segunda petición.
    boton().click();
    http.expectOne({ method: 'PUT', url: '/api/grupos/7/listas/1/anclaje' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    expect(avisosVisibles()).toContain('"Compra semanal" está ahora en tu inicio.');
    expect(boton().classList).toContain('button-round--primary');

    boton().click();
    http.expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/1/anclaje' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    expect(boton().getAttribute('aria-pressed')).toBe('false');
  });

  it('si no se puede anclar, deja la lista como estaba y lo explica', async () => {
    await abrir();
    await cargar([lista({ listaId: 1, nombre: 'Compra semanal' })]);
    const boton = () => elemento().querySelector('[aria-label="Anclar Compra semanal en el inicio"]') as HTMLButtonElement;

    boton().click();
    http.expectOne({ method: 'PUT', url: '/api/grupos/7/listas/1/anclaje' }).flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(boton().getAttribute('aria-pressed')).toBe('false');
    expect(texto()).toContain('No hemos podido anclar "Compra semanal"');
  });
});
