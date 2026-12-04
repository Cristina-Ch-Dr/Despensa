import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { GrupoResponse, InvitacionGrupoResponse } from '../../../core/models/grupo';
import { AmigoResponse } from '../../../core/services/amigos.service';
import { InvitarAmigos } from './invitar-amigos';

const ana: AmigoResponse = { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' };
const bea: AmigoResponse = { usuarioId: 2, nombre: 'Bea', apellidos: 'Martín', email: 'bea@example.com' };
const carlos: AmigoResponse = { usuarioId: 3, nombre: 'Carlos', apellidos: 'Ruiz', email: 'carlos@example.com' };
const diana: AmigoResponse = { usuarioId: 4, nombre: 'Diana', apellidos: 'Sanz', email: 'diana@example.com' };

const casa: GrupoResponse = {
  grupoId: 7,
  nombre: 'Casa',
  descripcion: null,
  fechaCreacion: '2026-12-01T10:00:00',
  miembros: [ana, bea],
  numeroListas: 0,
};

function invitacion(invitado: AmigoResponse): InvitacionGrupoResponse {
  return {
    invitacionId: 100 + invitado.usuarioId,
    grupoId: casa.grupoId,
    nombreGrupo: casa.nombre,
    invitante: ana,
    invitado,
    estado: 'PENDIENTE',
    fechaCreacion: '2026-12-02T10:00:00',
  };
}

describe('InvitarAmigos', () => {
  let fixture: ComponentFixture<InvitarAmigos>;
  let http: HttpTestingController;
  let enviadas: InvitacionGrupoResponse[] | undefined;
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
      imports: [InvitarAmigos],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(InvitarAmigos);
    fixture.componentRef.setInput('grupo', casa);
    enviadas = undefined;
    cerrado = false;
    fixture.componentInstance.invitados.subscribe((invitaciones) => (enviadas = invitaciones));
    fixture.componentInstance.cerrado.subscribe(() => (cerrado = true));
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function elemento(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function opciones(): HTMLInputElement[] {
    return [...elemento().querySelectorAll<HTMLInputElement>('.friend-option input')];
  }

  async function cargar(amigos: AmigoResponse[], pendientes: InvitacionGrupoResponse[] = []): Promise<void> {
    http.expectOne('/api/amigos').flush(amigos);
    http.expectOne('/api/grupos/7/invitaciones').flush(pendientes);
    await fixture.whenStable();
  }

  async function enviar(): Promise<void> {
    elemento().querySelector('form')!.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));
    await fixture.whenStable();
  }

  it('abre el diálogo y ofrece solo los amigos que no son miembros', async () => {
    await cargar([carlos, bea]);

    expect(elemento().querySelector('dialog')?.hasAttribute('open')).toBe(true);
    expect(opciones().length).toBe(1);
    expect(elemento().textContent).toContain('Carlos Ruiz');
    expect(elemento().textContent).not.toContain('Bea Martín');
  });

  it('muestra como ya invitados, y sin poder marcarlos, a quienes tienen una invitación pendiente', async () => {
    await cargar([diana, carlos], [invitacion(carlos)]);

    const [primera, segunda] = opciones();
    expect(primera.disabled).toBe(false);
    expect(segunda.disabled).toBe(true);
    expect(elemento().querySelectorAll('.friend-option__tag').length).toBe(1);
    expect(elemento().textContent).toContain('Invitación enviada');
  });

  it('si todos los candidatos ya están invitados solo deja cerrar', async () => {
    await cargar([carlos], [invitacion(carlos)]);

    expect(elemento().querySelector('button[type="submit"]')).toBeNull();
    expect(elemento().querySelector('.invite-dialog__actions')?.textContent).toContain('Cerrar');
  });

  it('avisa cuando todos los amigos ya están en el grupo', async () => {
    await cargar([bea]);

    expect(elemento().textContent).toContain('Todos tus amigos ya forman parte de este grupo.');
    expect(elemento().querySelector('button[type="submit"]')).toBeNull();
  });

  it('propone enviar solicitudes si no hay amigos', async () => {
    await cargar([]);

    expect(elemento().textContent).toContain('Todavía no tienes amigos añadidos.');
    expect(elemento().querySelector('a')?.getAttribute('href')).toBe('/app/amigos/solicitudes');
  });

  it('invita a los amigos elegidos, emite las invitaciones y se cierra', async () => {
    await cargar([carlos, diana]);

    const submit = elemento().querySelector('button[type="submit"]') as HTMLButtonElement;
    expect(submit.disabled).toBe(true);
    opciones().forEach((opcion) => opcion.click());
    await fixture.whenStable();
    expect(submit.textContent?.trim()).toBe('Invitar (2)');

    await enviar();
    const peticion = http.expectOne({ method: 'POST', url: '/api/grupos/7/invitaciones' });
    expect(peticion.request.body).toEqual({ amigosIds: [3, 4] });
    peticion.flush([invitacion(carlos), invitacion(diana)]);
    await fixture.whenStable();

    expect(enviadas?.length).toBe(2);
    expect(cerrado).toBe(true);
  });

  it('muestra el error y mantiene el diálogo abierto si la API lo rechaza', async () => {
    await cargar([carlos]);
    opciones()[0].click();
    await fixture.whenStable();

    await enviar();
    http.expectOne('/api/grupos/7/invitaciones').flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(elemento().textContent).toContain('ya tiene una invitación');
    expect(cerrado).toBe(false);
  });

  it('permite reintentar si falla la carga', async () => {
    // Al fallar una de las dos peticiones, forkJoin cancela la otra.
    const invitaciones = http.expectOne('/api/grupos/7/invitaciones');
    http.expectOne('/api/amigos').flush(null, { status: 500, statusText: 'Error' });
    expect(invitaciones.cancelled).toBe(true);
    await fixture.whenStable();
    expect(elemento().textContent).toContain('No hemos podido cargar tus amigos');

    (elemento().querySelector('.error-state button') as HTMLButtonElement).click();
    await cargar([carlos]);
    expect(opciones().length).toBe(1);
  });
});
