import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { InvitacionGrupoResponse } from '../../../core/models/grupo';
import { InvitacionesRecibidas, InvitacionRespondida } from './invitaciones-recibidas';

const ana = { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' };
const bea = { usuarioId: 2, nombre: 'Bea', apellidos: 'Martín', email: 'bea@example.com' };

function invitacion(invitacionId: number, nombreGrupo: string): InvitacionGrupoResponse {
  return {
    invitacionId,
    grupoId: invitacionId * 10,
    nombreGrupo,
    invitante: ana,
    invitado: bea,
    estado: 'PENDIENTE',
    fechaCreacion: '2026-12-02T10:00:00',
  };
}

describe('InvitacionesRecibidas', () => {
  let fixture: ComponentFixture<InvitacionesRecibidas>;
  let http: HttpTestingController;
  let respuestas: InvitacionRespondida[];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [InvitacionesRecibidas],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(InvitacionesRecibidas);
    respuestas = [];
    fixture.componentInstance.respondida.subscribe((respuesta) => respuestas.push(respuesta));
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function texto(): string {
    return (fixture.nativeElement as HTMLElement).textContent ?? '';
  }

  function boton(etiqueta: string): HTMLButtonElement {
    return fixture.nativeElement.querySelector(`[aria-label="${etiqueta}"]`) as HTMLButtonElement;
  }

  it('no muestra nada si no hay invitaciones', async () => {
    http.expectOne('/api/grupos/invitaciones').flush([]);
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('section')).toBeNull();
  });

  it('lista las invitaciones pendientes con quién invita y a qué grupo', async () => {
    http.expectOne('/api/grupos/invitaciones').flush([invitacion(1, 'Casa'), invitacion(2, 'Viaje')]);
    await fixture.whenStable();

    expect(texto()).toContain('Invitaciones a grupos');
    expect(texto()).toContain('Ana López te invita a unirte a Casa');
    expect(fixture.nativeElement.querySelectorAll('.invitation-card').length).toBe(2);
  });

  it('acepta una invitación, la quita de la lista y lo comunica', async () => {
    http.expectOne('/api/grupos/invitaciones').flush([invitacion(1, 'Casa'), invitacion(2, 'Viaje')]);
    await fixture.whenStable();

    boton('Aceptar la invitación a Casa').click();
    http.expectOne({ method: 'POST', url: '/api/grupos/invitaciones/1/aceptar' })
      .flush({ ...invitacion(1, 'Casa'), estado: 'ACEPTADA' });
    await fixture.whenStable();

    expect(respuestas).toEqual([{ invitacion: invitacion(1, 'Casa'), aceptada: true }]);
    expect(fixture.nativeElement.querySelectorAll('.invitation-card').length).toBe(1);
  });

  it('rechaza una invitación y la sección desaparece si era la última', async () => {
    http.expectOne('/api/grupos/invitaciones').flush([invitacion(1, 'Casa')]);
    await fixture.whenStable();

    boton('Rechazar la invitación a Casa').click();
    http.expectOne({ method: 'POST', url: '/api/grupos/invitaciones/1/rechazar' })
      .flush({ ...invitacion(1, 'Casa'), estado: 'RECHAZADA' });
    await fixture.whenStable();

    expect(respuestas[0].aceptada).toBe(false);
    expect(fixture.nativeElement.querySelector('section')).toBeNull();
  });

  it('si la invitación ya no existe la quita y lo explica', async () => {
    http.expectOne('/api/grupos/invitaciones').flush([invitacion(1, 'Casa')]);
    await fixture.whenStable();

    boton('Aceptar la invitación a Casa').click();
    http.expectOne('/api/grupos/invitaciones/1/aceptar').flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(respuestas).toEqual([]);
    expect(texto()).toContain('La invitación a "Casa" ya no está disponible.');
    expect(fixture.nativeElement.querySelector('.invitation-card')).toBeNull();
  });

  it('permite reintentar si falla la carga', async () => {
    http.expectOne('/api/grupos/invitaciones').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(texto()).toContain('No hemos podido comprobar si tienes invitaciones');

    (fixture.nativeElement.querySelector('.error-state button') as HTMLButtonElement).click();
    http.expectOne('/api/grupos/invitaciones').flush([invitacion(1, 'Casa')]);
    await fixture.whenStable();
    expect(texto()).toContain('Casa');
  });
});
