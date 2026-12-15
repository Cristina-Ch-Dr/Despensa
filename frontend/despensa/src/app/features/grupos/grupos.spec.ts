import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { GrupoResponse, InvitacionGrupoResponse } from '../../core/models/grupo';
import { AvisosService } from '../../core/services/avisos.service';
import { Grupos } from './grupos';

const carlos = { usuarioId: 3, nombre: 'Carlos', apellidos: 'Ruiz', email: 'carlos@example.com' };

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
    // jsdom no implementa los métodos del <dialog> modal.
    HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
      this.setAttribute('open', '');
    };
    HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
      this.removeAttribute('open');
      this.dispatchEvent(new Event('close'));
    };
    await TestBed.configureTestingModule({
      imports: [Grupos],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(Grupos);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  /** Responde a las dos peticiones con las que arranca la pantalla. */
  function cargarPagina(grupos: GrupoResponse[], invitaciones: InvitacionGrupoResponse[] = []): void {
    http.expectOne('/api/grupos').flush(grupos);
    http.expectOne('/api/grupos/invitaciones').flush(invitaciones);
  }

  function texto(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  /** Mensajes de los avisos tipo toast que hay en pantalla (los pinta <app-avisos>, en la raíz). */
  function avisosVisibles(): string[] {
    return TestBed.inject(AvisosService).avisos().map((aviso) => aviso.mensaje);
  }

  it('muestra los grupos del usuario con sus miembros y listas', async () => {
    cargarPagina([casa]);
    await fixture.whenStable();

    expect(texto()).toContain('Casa');
    expect(texto()).toContain('La compra de casa');
    expect(texto()).toContain('2 miembros');
    expect(texto()).toContain('1 lista');
    expect(fixture.nativeElement.querySelectorAll('.avatar').length).toBe(2);
  });

  it('enlaza cada grupo con la página de sus listas', async () => {
    cargarPagina([casa]);
    await fixture.whenStable();

    const enlace = fixture.nativeElement.querySelector('[aria-label="Ver las listas de Casa"]') as HTMLAnchorElement;
    expect(enlace.getAttribute('href')).toBe('/app/grupos/1');
  });

  it('muestra un estado vacío si el usuario no tiene grupos', async () => {
    cargarPagina([]);
    await fixture.whenStable();

    expect(texto()).toContain('Todavía no perteneces a ningún grupo');
  });

  it('muestra un error y permite reintentar si falla la carga', async () => {
    http.expectOne('/api/grupos').flush(null, { status: 500, statusText: 'Error' });
    http.expectOne('/api/grupos/invitaciones').flush([]);
    await fixture.whenStable();
    expect(texto()).toContain('No hemos podido cargar tus grupos');

    (fixture.nativeElement.querySelector('.error-state button') as HTMLButtonElement).click();
    http.expectOne('/api/grupos').flush([casa]);
    await fixture.whenStable();
    expect(texto()).toContain('Casa');
  });

  it('crea un grupo y lo añade el primero del listado', async () => {
    cargarPagina([casa]);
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
    expect(avisosVisibles()).toContain('Grupo "Viaje" creado.');
  });

  it('no llama a la API si el nombre está vacío', async () => {
    cargarPagina([]);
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
    cargarPagina([casa]);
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

  it('invita a amigos desde la tarjeta del grupo y avisa del envío', async () => {
    cargarPagina([casa]);
    await fixture.whenStable();

    const boton = fixture.nativeElement.querySelector('.invite-button') as HTMLButtonElement;
    expect(boton.getAttribute('aria-label')).toBe('Invitar amigos a Casa');
    boton.click();
    await fixture.whenStable();

    http.expectOne('/api/amigos').flush([carlos]);
    http.expectOne('/api/grupos/1/invitaciones').flush([]);
    await fixture.whenStable();
    (fixture.nativeElement.querySelector('.friend-option input') as HTMLInputElement).click();
    await fixture.whenStable();
    (fixture.nativeElement.querySelector('dialog form') as HTMLFormElement)
      .dispatchEvent(new SubmitEvent('submit', { cancelable: true }));

    const peticion = http.expectOne({ method: 'POST', url: '/api/grupos/1/invitaciones' });
    expect(peticion.request.body).toEqual({ amigosIds: [3] });
    peticion.flush([invitacion(9, carlos)]);
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('dialog')).toBeNull();
    expect(avisosVisibles()).toContain('Invitación enviada a Carlos.');
    expect(texto()).toContain('2 miembros');
    expect(document.activeElement).toBe(fixture.nativeElement.querySelector('.invite-button'));
  });

  it('edita un grupo desde sus ajustes y actualiza la tarjeta', async () => {
    cargarPagina([casa]);
    await fixture.whenStable();

    const boton = fixture.nativeElement.querySelector('.settings-button') as HTMLButtonElement;
    expect(boton.getAttribute('aria-label')).toBe('Ajustes de Casa');
    boton.click();
    await fixture.whenStable();
    http.expectOne('/api/grupos/1/invitaciones').flush([]);
    await fixture.whenStable();

    const nombre = fixture.nativeElement.querySelector('#ajustes-nombre') as HTMLInputElement;
    nombre.value = 'Piso';
    nombre.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    (fixture.nativeElement.querySelector('dialog form') as HTMLFormElement)
      .dispatchEvent(new SubmitEvent('submit', { cancelable: true }));
    http.expectOne({ method: 'PUT', url: '/api/grupos/1' }).flush({ ...casa, nombre: 'Piso' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('.group-card h3')?.textContent).toBe('Piso');
    expect(fixture.nativeElement.querySelector('.settings-button')?.getAttribute('aria-label')).toBe('Ajustes de Piso');
  });

  it('al salir de un grupo lo quita del listado y lo avisa', async () => {
    cargarPagina([casa]);
    await fixture.whenStable();

    (fixture.nativeElement.querySelector('.settings-button') as HTMLButtonElement).click();
    await fixture.whenStable();
    http.expectOne('/api/grupos/1/invitaciones').flush([]);
    await fixture.whenStable();
    const botones = (): HTMLButtonElement[] => [...fixture.nativeElement.querySelectorAll('dialog button')];
    botones().find((b) => b.textContent?.trim() === 'Salir del grupo')!.click();
    await fixture.whenStable();
    botones().find((b) => b.textContent?.trim() === 'Sí, salir')!.click();
    http.expectOne({ method: 'POST', url: '/api/grupos/1/salir' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('dialog')).toBeNull();
    expect(avisosVisibles()).toContain('Has salido de "Casa".');
    expect(texto()).toContain('Todavía no perteneces a ningún grupo');
  });

  it('al aceptar una invitación recibida recarga los grupos', async () => {
    const ana = casa.miembros[0];
    cargarPagina([], [{ ...invitacion(9, carlos), invitante: ana }]);
    await fixture.whenStable();
    expect(texto()).toContain('Ana López te invita a unirte a Casa');

    (fixture.nativeElement.querySelector('[aria-label="Aceptar la invitación a Casa"]') as HTMLButtonElement).click();
    http.expectOne({ method: 'POST', url: '/api/grupos/invitaciones/9/aceptar' })
      .flush({ ...invitacion(9, carlos), estado: 'ACEPTADA' });
    http.expectOne('/api/grupos').flush([{ ...casa, miembros: [...casa.miembros, carlos] }]);
    await fixture.whenStable();

    expect(avisosVisibles()).toContain('Te has unido a "Casa".');
    expect(texto()).not.toContain('te invita a unirte');
    expect(texto()).toContain('3 miembros');
  });
});

function invitacion(invitacionId: number, invitado: GrupoResponse['miembros'][number]): InvitacionGrupoResponse {
  return {
    invitacionId,
    grupoId: casa.grupoId,
    nombreGrupo: casa.nombre,
    invitante: casa.miembros[0],
    invitado,
    estado: 'PENDIENTE',
    fechaCreacion: '2026-12-02T10:00:00',
  };
}
