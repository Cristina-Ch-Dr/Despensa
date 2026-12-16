import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ProductoResponse } from '../../../../core/models/producto';
import { DialogoProducto } from './dialogo-producto';

const ana = { usuarioId: 1, nombre: 'Ana', apellidos: 'López' };

const naranjas: ProductoResponse = {
  productoId: 5,
  listaId: 3,
  nombre: 'Naranjas',
  cantidad: 1.5,
  unidad: 'KG',
  nota: 'De zumo',
  comprado: false,
  creadoPor: ana,
  compradoPor: null,
  fechaCreacion: '2026-12-02T10:00:00',
  fechaCompra: null,
};

describe('DialogoProducto', () => {
  let fixture: ComponentFixture<DialogoProducto>;
  let http: HttpTestingController;
  let guardado: ProductoResponse | undefined;
  let quitado: ProductoResponse | undefined;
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
      imports: [DialogoProducto],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    guardado = undefined;
    quitado = undefined;
    cerrado = false;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function abrir(producto: ProductoResponse = naranjas): Promise<void> {
    fixture = TestBed.createComponent(DialogoProducto);
    fixture.componentRef.setInput('grupoId', 7);
    fixture.componentRef.setInput('listaId', 3);
    fixture.componentRef.setInput('producto', producto);
    fixture.componentInstance.guardado.subscribe((g) => (guardado = g));
    fixture.componentInstance.quitado.subscribe((q) => (quitado = q));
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

  function campo<T extends HTMLInputElement | HTMLSelectElement>(selector: string): T {
    return elemento().querySelector(selector) as T;
  }

  function boton(textoBoton: string): HTMLButtonElement {
    const encontrado = [...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === textoBoton);
    if (!encontrado) {
      throw new Error(`No hay ningún botón "${textoBoton}"`);
    }
    return encontrado;
  }

  async function escribir(selector: string, valor: string): Promise<void> {
    const input = campo(selector);
    input.value = valor;
    input.dispatchEvent(new Event(input instanceof HTMLSelectElement ? 'change' : 'input'));
    await fixture.whenStable();
  }

  async function guardar(): Promise<void> {
    elemento().querySelector<HTMLFormElement>('#product-form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  it('se abre con los datos del producto, con la cantidad escrita con coma', async () => {
    await abrir();

    expect(elemento().querySelector('dialog')?.hasAttribute('open')).toBe(true);
    expect(campo<HTMLInputElement>('#editar-nombre').value).toBe('Naranjas');
    expect(campo<HTMLInputElement>('#editar-cantidad').value).toBe('1,5');
    expect(campo<HTMLSelectElement>('#editar-unidad').value).toBe('KG');
    expect(campo<HTMLInputElement>('#editar-nota').value).toBe('De zumo');
    expect(texto()).toContain('Por comprar');
  });

  it('guarda los cambios limpios y se cierra', async () => {
    await abrir();
    await escribir('#editar-nombre', '  Naranjas   de zumo ');
    await escribir('#editar-cantidad', '2');
    await escribir('#editar-unidad', 'UNIDADES');
    await escribir('#editar-nota', '   ');
    await guardar();

    const peticion = http.expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3/productos/5' });
    expect(peticion.request.body).toEqual({ nombre: 'Naranjas de zumo', cantidad: 2, unidad: 'UNIDADES', nota: null });
    const respuesta = { ...naranjas, nombre: 'Naranjas de zumo', cantidad: 2, unidad: 'UNIDADES' as const, nota: null };
    peticion.flush(respuesta);
    await fixture.whenStable();

    expect(guardado).toEqual(respuesta);
    expect(cerrado).toBe(true);
  });

  it('sin cantidad no manda unidad', async () => {
    await abrir();
    await escribir('#editar-cantidad', '');
    await guardar();

    const peticion = http.expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3/productos/5' });
    expect(peticion.request.body).toEqual({ nombre: 'Naranjas', cantidad: null, unidad: null, nota: 'De zumo' });
    peticion.flush(naranjas);
  });

  it('no envía nada si falta el nombre o la cantidad no es válida', async () => {
    await abrir();
    await escribir('#editar-nombre', '   ');
    await guardar();
    expect(texto()).toContain('Escribe el nombre del producto.');

    await escribir('#editar-nombre', 'Naranjas');
    await escribir('#editar-cantidad', '1,2345');
    await guardar();
    expect(texto()).toContain('La cantidad admite como mucho 3 decimales.');
    expect(campo('#editar-cantidad').getAttribute('aria-invalid')).toBe('true');

    http.expectNone(() => true);
    expect(cerrado).toBe(false);
  });

  it('si ya hay otro igual por comprar lo dice junto al nombre y no se cierra', async () => {
    await abrir();
    await escribir('#editar-nombre', 'Leche');
    await guardar();
    http
      .expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3/productos/5' })
      .flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(elemento().querySelector('#editar-nombre-error')?.textContent).toBe('"Leche" ya está apuntado y sin comprar.');
    expect(guardado).toBeUndefined();
    expect(cerrado).toBe(false);
  });

  it('pide confirmación antes de quitar el producto', async () => {
    await abrir();
    boton('Quitar producto').click();
    await fixture.whenStable();
    expect(texto()).toContain('¿Quitar «Naranjas»?');

    boton('No, dejarlo').click();
    await fixture.whenStable();
    expect(texto()).not.toContain('¿Quitar «Naranjas»?');

    boton('Quitar producto').click();
    await fixture.whenStable();
    boton('Sí, quitar').click();
    http.expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3/productos/5' }).flush(null);
    await fixture.whenStable();

    expect(quitado).toEqual(naranjas);
    expect(cerrado).toBe(true);
  });

  it('si alguien ya lo había quitado, también lo da por quitado', async () => {
    await abrir();
    boton('Quitar producto').click();
    await fixture.whenStable();
    boton('Sí, quitar').click();
    http
      .expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3/productos/5' })
      .flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(quitado).toEqual(naranjas);
  });

  it('si falla al quitar lo explica en la confirmación y deja reintentar', async () => {
    await abrir();
    boton('Quitar producto').click();
    await fixture.whenStable();
    boton('Sí, quitar').click();
    http
      .expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3/productos/5' })
      .flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(texto()).toContain('No hemos podido quitar el producto. Inténtalo de nuevo.');
    expect(boton('Sí, quitar').disabled).toBe(false);
    expect(quitado).toBeUndefined();
  });

  it('un producto comprado se puede editar igual y lo indica arriba', async () => {
    await abrir({ ...naranjas, comprado: true, compradoPor: ana, fechaCompra: '2026-12-03T09:00:00' });

    expect(elemento().querySelector('.group-dialog__group')?.textContent).toBe('Comprado');
  });
});
