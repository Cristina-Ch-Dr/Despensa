import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GrupoResponse } from '../../core/models/grupo';
import { Grupos } from './grupos';

const casa: GrupoResponse = {
  grupoId: 1,
  nombre: 'Casa',
  descripcion: 'La compra de casa',
  fechaCreacion: '2026-12-01T10:00:00',
  miembros: [
    { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' },
    { usuarioId: 2, nombre: 'Bea', apellidos: 'Martín', email: 'bea@example.com' },
  ],
  numeroListas: 1,
};

describe('Grupos', () => {
  let fixture: ComponentFixture<Grupos>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Grupos],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(Grupos);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function texto(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  it('muestra los grupos del usuario con sus miembros y listas', async () => {
    http.expectOne('/api/grupos').flush([casa]);
    await fixture.whenStable();

    expect(texto()).toContain('Casa');
    expect(texto()).toContain('La compra de casa');
    expect(texto()).toContain('2 miembros');
    expect(texto()).toContain('1 lista');
    expect(fixture.nativeElement.querySelectorAll('.avatar').length).toBe(2);
  });

  it('muestra un estado vacío si el usuario no tiene grupos', async () => {
    http.expectOne('/api/grupos').flush([]);
    await fixture.whenStable();

    expect(texto()).toContain('Todavía no perteneces a ningún grupo');
  });

  it('muestra un error y permite reintentar si falla la carga', async () => {
    http.expectOne('/api/grupos').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(texto()).toContain('No hemos podido cargar tus grupos');

    (fixture.nativeElement.querySelector('.error-state button') as HTMLButtonElement).click();
    http.expectOne('/api/grupos').flush([casa]);
    await fixture.whenStable();
    expect(texto()).toContain('Casa');
  });

  it('crea un grupo y lo añade el primero del listado', async () => {
    http.expectOne('/api/grupos').flush([casa]);
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.new-group-button') as HTMLButtonElement).click();
    await fixture.whenStable();
    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    (form.querySelector('#nombre') as HTMLInputElement).value = '  Viaje  ';
    form.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));

    const peticion = http.expectOne({ method: 'POST', url: '/api/grupos' });
    expect(peticion.request.body).toEqual({ nombre: 'Viaje', descripcion: null });
    peticion.flush({ ...casa, grupoId: 2, nombre: 'Viaje', descripcion: null, numeroListas: 0 });
    await fixture.whenStable();

    const titulos = [...fixture.nativeElement.querySelectorAll('.group-card h3')].map((h) => h.textContent);
    expect(titulos).toEqual(['Viaje', 'Casa']);
    expect(fixture.nativeElement.querySelector('form')).toBeNull();
    expect(texto()).toContain('Grupo "Viaje" creado.');
  });

  it('no llama a la API si el nombre está vacío', async () => {
    http.expectOne('/api/grupos').flush([]);
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.new-group-button') as HTMLButtonElement).click();
    await fixture.whenStable();
    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    (form.querySelector('#nombre') as HTMLInputElement).value = '   ';
    form.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));
    await fixture.whenStable();

    expect(texto()).toContain('Ponle un nombre al grupo.');
  });

  it('avisa si ya existe un grupo con ese nombre', async () => {
    http.expectOne('/api/grupos').flush([casa]);
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.new-group-button') as HTMLButtonElement).click();
    await fixture.whenStable();
    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    (form.querySelector('#nombre') as HTMLInputElement).value = 'Casa';
    form.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));

    http.expectOne({ method: 'POST', url: '/api/grupos' }).flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(texto()).toContain('Ya tienes un grupo con ese nombre');
    expect(fixture.nativeElement.querySelector('form')).not.toBeNull();
  });
});
