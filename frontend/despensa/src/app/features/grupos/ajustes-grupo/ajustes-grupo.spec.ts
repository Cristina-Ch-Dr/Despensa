import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GrupoResponse, InvitacionGrupoResponse, MiembroGrupo } from '../../../core/models/grupo';
import { AuthService } from '../../../core/services/auth.service';
import { AjustesGrupo, SalidaGrupo } from './ajustes-grupo';

const ana: MiembroGrupo = { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' };
const bea: MiembroGrupo = { usuarioId: 2, nombre: 'Bea', apellidos: 'Martín', email: 'bea@example.com' };
const carlos: MiembroGrupo = { usuarioId: 3, nombre: 'Carlos', apellidos: 'Ruiz', email: 'carlos@example.com' };
const diana: MiembroGrupo = { usuarioId: 4, nombre: 'Diana', apellidos: 'Sanz', email: 'diana@example.com' };

const casa: GrupoResponse = {
  grupoId: 7,
  nombre: 'Casa',
  descripcion: 'La compra de casa',
  fechaCreacion: '2026-12-01T10:00:00',
  miembros: [ana, bea],
  numeroListas: 2,
};

function invitacion(invitado: MiembroGrupo, invitante: MiembroGrupo = ana): InvitacionGrupoResponse {
  return {
    invitacionId: 100 + invitado.usuarioId,
    grupoId: casa.grupoId,
    nombreGrupo: casa.nombre,
    invitante,
    invitado,
    estado: 'PENDIENTE',
    fechaCreacion: '2026-12-02T10:00:00',
  };
}

describe('AjustesGrupo', () => {
  let fixture: ComponentFixture<AjustesGrupo>;
  let http: HttpTestingController;
  let actualizado: GrupoResponse | undefined;
  let salida: SalidaGrupo | undefined;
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
      imports: [AjustesGrupo],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        // La sesión es de Ana.
        { provide: AuthService, useValue: { usuario: signal(ana) } },
      ],
    }).compileComponents();

    actualizado = undefined;
    salida = undefined;
    cerrado = false;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function abrir(grupo: GrupoResponse = casa, pendientes: InvitacionGrupoResponse[] = []): Promise<void> {
    fixture = TestBed.createComponent(AjustesGrupo);
    fixture.componentRef.setInput('grupo', grupo);
    fixture.componentInstance.actualizado.subscribe((g) => {
      actualizado = g;
      // Como hace la pantalla de grupos: el diálogo recibe el grupo ya guardado.
      fixture.componentRef.setInput('grupo', g);
    });
    fixture.componentInstance.salido.subscribe((s) => (salida = s));
    fixture.componentInstance.cerrado.subscribe(() => (cerrado = true));
    fixture.detectChanges();
    http.expectOne(`/api/grupos/${grupo.grupoId}/invitaciones`).flush(pendientes);
    await fixture.whenStable();
  }

  function elemento(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function texto(): string {
    return elemento().textContent ?? '';
  }

  function boton(textoBoton: string): HTMLButtonElement {
    const encontrado = [...elemento().querySelectorAll('button')].find(
      (b) => b.textContent?.trim() === textoBoton,
    );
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

  async function guardar(): Promise<void> {
    elemento().querySelector('form')!.dispatchEvent(new SubmitEvent('submit', { cancelable: true }));
    await fixture.whenStable();
  }

  it('abre el diálogo con los datos actuales y sin nada que guardar', async () => {
    await abrir();

    expect(elemento().querySelector('dialog')?.hasAttribute('open')).toBe(true);
    expect((elemento().querySelector('#ajustes-nombre') as HTMLInputElement).value).toBe('Casa');
    expect((elemento().querySelector('#ajustes-descripcion') as HTMLTextAreaElement).value).toBe('La compra de casa');
    expect(boton('Guardar cambios').disabled).toBe(true);
    expect(texto()).toContain('No hay invitaciones pendientes');
  });

  it('guarda el nombre y la descripción limpios y lo avisa', async () => {
    await abrir();
    await escribir('#ajustes-nombre', '  Piso  ');
    await escribir('#ajustes-descripcion', '   ');
    expect(boton('Guardar cambios').disabled).toBe(false);

    await guardar();
    const peticion = http.expectOne({ method: 'PUT', url: '/api/grupos/7' });
    expect(peticion.request.body).toEqual({ nombre: 'Piso', descripcion: null });
    peticion.flush({ ...casa, nombre: 'Piso', descripcion: null });
    await fixture.whenStable();

    expect(actualizado?.nombre).toBe('Piso');
    expect(texto()).toContain('Cambios guardados.');
    expect(boton('Guardar cambios').disabled).toBe(true);
    expect(cerrado).toBe(false);
  });

  it('no envía un nombre vacío', async () => {
    await abrir();
    await escribir('#ajustes-nombre', '   ');

    await guardar();

    expect(texto()).toContain('El grupo necesita un nombre.');
    expect(elemento().querySelector('#ajustes-nombre')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('explica el conflicto si ya tiene otro grupo con ese nombre', async () => {
    await abrir();
    await escribir('#ajustes-nombre', 'Pueblo');

    await guardar();
    http.expectOne({ method: 'PUT', url: '/api/grupos/7' }).flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(texto()).toContain('Ya tienes otro grupo con ese nombre');
    expect(actualizado).toBeUndefined();
  });

  it('lista las invitaciones pendientes y cancela la elegida', async () => {
    await abrir(casa, [invitacion(carlos), invitacion(diana, bea)]);

    expect(texto()).toContain('Carlos Ruiz');
    expect(texto()).toContain('Invitación enviada por ti');
    expect(texto()).toContain('Invitación enviada por Bea Martín');

    (elemento().querySelector('[aria-label="Cancelar la invitación a Diana Sanz"]') as HTMLButtonElement).click();
    http.expectOne({ method: 'DELETE', url: '/api/grupos/invitaciones/104' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();

    expect(texto()).not.toContain('Diana Sanz');
    expect(texto()).toContain('Carlos Ruiz');
  });

  it('quita la invitación si ya no estaba pendiente y avisa si falla por otro motivo', async () => {
    await abrir(casa, [invitacion(carlos), invitacion(diana)]);

    (elemento().querySelector('[aria-label="Cancelar la invitación a Carlos Ruiz"]') as HTMLButtonElement).click();
    http.expectOne('/api/grupos/invitaciones/103').flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    expect(texto()).not.toContain('Carlos Ruiz');

    (elemento().querySelector('[aria-label="Cancelar la invitación a Diana Sanz"]') as HTMLButtonElement).click();
    http.expectOne('/api/grupos/invitaciones/104').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(texto()).toContain('No hemos podido cancelar la invitación a Diana.');
    expect(texto()).toContain('Diana Sanz');
  });

  it('pide confirmación antes de salir y se puede echar atrás', async () => {
    await abrir();

    boton('Salir del grupo').click();
    await fixture.whenStable();
    expect(texto()).toContain('¿Seguro que quieres salir de «Casa»?');
    expect(document.activeElement).toBe(boton('No, quedarme'));

    boton('No, quedarme').click();
    await fixture.whenStable();
    expect(texto()).not.toContain('¿Seguro que quieres salir');
    expect(document.activeElement).toBe(boton('Salir del grupo'));
  });

  it('sale del grupo, lo avisa y cierra el diálogo', async () => {
    await abrir();

    boton('Salir del grupo').click();
    await fixture.whenStable();
    boton('Sí, salir').click();
    http.expectOne({ method: 'POST', url: '/api/grupos/7/salir' }).flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();

    expect(salida).toEqual({ grupo: casa, borrado: false });
    expect(cerrado).toBe(true);
  });

  it('si es el único miembro avisa de que el grupo se borrará con sus listas', async () => {
    const soloAna = { ...casa, miembros: [ana] };
    await abrir(soloAna);
    expect(texto()).toContain('Eres el único miembro: si sales, el grupo se borrará con sus 2 listas.');

    boton('Salir del grupo').click();
    await fixture.whenStable();
    expect(texto()).toContain('¿Salir y borrar «Casa»?');
    expect(texto()).toContain('No se puede deshacer.');

    boton('Sí, salir y borrar').click();
    http.expectOne('/api/grupos/7/salir').flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();

    expect(salida).toEqual({ grupo: soloAna, borrado: true });
  });

  it('si falla la salida se queda abierto con el error', async () => {
    await abrir();
    boton('Salir del grupo').click();
    await fixture.whenStable();

    boton('Sí, salir').click();
    http.expectOne('/api/grupos/7/salir').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(texto()).toContain('No hemos podido sacarte del grupo');
    expect(salida).toBeUndefined();
    expect(cerrado).toBe(false);
  });
});
