import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GrupoResponse } from '../../../../core/models/grupo';
import { ListaResponse } from '../../../../core/models/lista';
import { DialogoLista, ListaGuardada } from './dialogo-lista';

const casa: GrupoResponse = {
  grupoId: 7,
  nombre: 'Casa',
  descripcion: null,
  fechaCreacion: '2026-12-01T10:00:00',
  miembros: [{ usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' }],
  numeroListas: 1,
};

const barbacoa: ListaResponse = {
  listaId: 3,
  grupoId: 7,
  nombre: 'Barbacoa',
  descripcion: 'En el pueblo',
  tipo: 'EVENTO',
  fechaEvento: '2030-06-21',
  fechaCreacion: '2026-12-02T10:00:00',
  productosTotales: 4,
  productosPendientes: 2,
  anclada: false,
};

describe('DialogoLista', () => {
  let fixture: ComponentFixture<DialogoLista>;
  let http: HttpTestingController;
  let guardada: ListaGuardada | undefined;
  let borrada: ListaResponse | undefined;
  let cerrado: boolean;

  beforeEach(async () => {
    // jsdom no implementa los métodos del <dialog> modal.
    HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
      this.setAttribute('open', '');
    };
    HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
      this.removeAttribute('open');
      this.dispatchEvent(new Event('close'));
    };

    await TestBed.configureTestingModule({
      imports: [DialogoLista],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    guardada = undefined;
    borrada = undefined;
    cerrado = false;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function abrir(lista: ListaResponse | null = null): Promise<void> {
    fixture = TestBed.createComponent(DialogoLista);
    fixture.componentRef.setInput('grupo', casa);
    fixture.componentRef.setInput('lista', lista);
    fixture.componentInstance.guardada.subscribe((g) => (guardada = g));
    fixture.componentInstance.borrada.subscribe((b) => (borrada = b));
    fixture.componentInstance.cerrado.subscribe(() => (cerrado = true));
    fixture.detectChanges();
    await fixture.whenStable();
  }

  function elemento(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function texto(): string {
    return elemento().textContent ?? '';
  }

  function boton(textoBoton: string): HTMLButtonElement {
    const encontrado = [...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === textoBoton);
    if (!encontrado) {
      throw new Error(`No hay ningún botón "${textoBoton}"`);
    }
    return encontrado;
  }

  async function escribir(selector: string, valor: string): Promise<void> {
    const campo = elemento().querySelector(selector) as HTMLInputElement | HTMLTextAreaElement;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function elegirTipo(valor: 'COMPRA' | 'EVENTO'): Promise<void> {
    const radio = elemento().querySelector(`input[name="tipo"][value="${valor}"]`) as HTMLInputElement;
    radio.checked = true;
    radio.dispatchEvent(new Event('change'));
    await fixture.whenStable();
  }

  async function enviar(): Promise<void> {
    elemento().querySelector('form')!.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));
    await fixture.whenStable();
  }

  it('crea una lista de la compra por defecto, sin fecha ni opción de borrar', async () => {
    await abrir();

    expect(texto()).toContain('Nueva lista');
    expect(elemento().querySelector('#lista-fecha')).toBeNull();
    expect(texto()).not.toContain('Borrar lista');

    await escribir('#lista-nombre', '  Compra semanal ');
    await enviar();
    const peticion = http.expectOne({ method: 'POST', url: '/api/grupos/7/listas' });
    expect(peticion.request.body).toEqual({ nombre: 'Compra semanal', descripcion: null, tipo: 'COMPRA', fechaEvento: null });
    peticion.flush({ ...barbacoa, listaId: 9, nombre: 'Compra semanal', tipo: 'COMPRA', fechaEvento: null });
    await fixture.whenStable();

    expect(guardada?.creada).toBe(true);
    expect(guardada?.lista.listaId).toBe(9);
    expect(cerrado).toBe(true);
  });

  it('al elegir Evento pide la fecha y la envía', async () => {
    await abrir();
    await escribir('#lista-nombre', 'Cumple de Leo');
    await elegirTipo('EVENTO');
    await escribir('#lista-fecha', '2030-03-14');
    await escribir('#lista-descripcion', '  Merienda  ');

    await enviar();
    const peticion = http.expectOne({ method: 'POST', url: '/api/grupos/7/listas' });
    expect(peticion.request.body).toEqual({
      nombre: 'Cumple de Leo',
      descripcion: 'Merienda',
      tipo: 'EVENTO',
      fechaEvento: '2030-03-14',
    });
    peticion.flush({ ...barbacoa, nombre: 'Cumple de Leo' });
  });

  it('no envía un nombre vacío', async () => {
    await abrir();
    await escribir('#lista-nombre', '   ');

    await enviar();

    expect(texto()).toContain('Ponle un nombre a la lista.');
    expect(elemento().querySelector('#lista-nombre')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('explica el conflicto si ya hay una lista con ese nombre en el grupo', async () => {
    await abrir();
    await escribir('#lista-nombre', 'Desayuno');

    await enviar();
    http.expectOne('/api/grupos/7/listas').flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(texto()).toContain('Ya hay una lista con ese nombre en este grupo');
    expect(guardada).toBeUndefined();
    expect(cerrado).toBe(false);
  });

  it('edita una lista con sus datos y quita la fecha si deja de ser evento', async () => {
    await abrir(barbacoa);

    expect(texto()).toContain('Editar lista');
    expect((elemento().querySelector('#lista-nombre') as HTMLInputElement).value).toBe('Barbacoa');
    expect((elemento().querySelector('#lista-fecha') as HTMLInputElement).value).toBe('2030-06-21');

    await elegirTipo('COMPRA');
    expect(elemento().querySelector('#lista-fecha')).toBeNull();
    await enviar();
    const peticion = http.expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3' });
    expect(peticion.request.body).toEqual({ nombre: 'Barbacoa', descripcion: 'En el pueblo', tipo: 'COMPRA', fechaEvento: null });
    peticion.flush({ ...barbacoa, tipo: 'COMPRA', fechaEvento: null });
    await fixture.whenStable();

    expect(guardada?.creada).toBe(false);
  });

  it('pide confirmación antes de borrar y avisa de los productos que se pierden', async () => {
    await abrir(barbacoa);

    boton('Borrar lista').click();
    await fixture.whenStable();
    expect(texto()).toContain('¿Borrar «Barbacoa»?');
    expect(texto()).toContain('Se borrarán también sus 4 productos.');

    boton('No, mantenerla').click();
    await fixture.whenStable();
    expect(texto()).not.toContain('¿Borrar «Barbacoa»?');

    boton('Borrar lista').click();
    await fixture.whenStable();
    boton('Sí, borrar').click();
    http.expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();

    expect(borrada?.listaId).toBe(3);
    expect(cerrado).toBe(true);
  });

  it('da la lista por borrada si ya no existía y avisa si falla por otro motivo', async () => {
    await abrir(barbacoa);
    boton('Borrar lista').click();
    await fixture.whenStable();

    boton('Sí, borrar').click();
    http.expectOne('/api/grupos/7/listas/3').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(texto()).toContain('No hemos podido borrar la lista');
    expect(borrada).toBeUndefined();

    boton('Sí, borrar').click();
    http.expectOne('/api/grupos/7/listas/3').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    expect(borrada?.listaId).toBe(3);
  });
});
