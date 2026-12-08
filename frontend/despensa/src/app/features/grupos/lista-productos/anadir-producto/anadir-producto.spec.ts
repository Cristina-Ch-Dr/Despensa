import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ProductoResponse } from '../../../../core/models/producto';
import { AnadirProducto } from './anadir-producto';

describe('AnadirProducto', () => {
  let fixture: ComponentFixture<AnadirProducto>;
  let http: HttpTestingController;
  let anadidos: ProductoResponse[];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AnadirProducto],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(AnadirProducto);
    fixture.componentRef.setInput('grupoId', 7);
    fixture.componentRef.setInput('listaId', 3);
    anadidos = [];
    fixture.componentInstance.anadido.subscribe((producto) => anadidos.push(producto));
    http = TestBed.inject(HttpTestingController);
    // En el documento, para poder comprobar a dónde va el foco.
    document.body.appendChild(fixture.nativeElement);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    (fixture.nativeElement as HTMLElement).remove();
  });

  function elemento(): HTMLElement {
    return fixture.nativeElement as HTMLElement;
  }

  function escribir(selector: string, valor: string): void {
    const campo = elemento().querySelector<HTMLInputElement | HTMLSelectElement>(selector)!;
    campo.value = valor;
    campo.dispatchEvent(new Event(campo instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  async function enviar(): Promise<void> {
    elemento().querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  function respuesta(datos: Partial<ProductoResponse>): ProductoResponse {
    return {
      productoId: 9,
      listaId: 3,
      nombre: 'Leche',
      cantidad: null,
      unidad: null,
      nota: null,
      comprado: false,
      creadoPor: { usuarioId: 1, nombre: 'Ana' },
      compradoPor: null,
      fechaCreacion: '2026-12-08T10:00:00',
      fechaCompra: null,
      ...datos,
    };
  }

  it('añade un producto solo con el nombre, vacía el campo y deja el foco en él', async () => {
    escribir('#producto-nombre', '  Leche   entera ');
    await enviar();

    const peticion = http.expectOne({ method: 'POST', url: '/api/grupos/7/listas/3/productos' });
    expect(peticion.request.body).toEqual({ nombre: 'Leche entera', cantidad: null, unidad: null, nota: null });
    peticion.flush(respuesta({ nombre: 'Leche entera' }));
    await fixture.whenStable();

    expect(anadidos.map((producto) => producto.nombre)).toEqual(['Leche entera']);
    const nombre = elemento().querySelector<HTMLInputElement>('#producto-nombre')!;
    expect(nombre.value).toBe('');
    expect(document.activeElement).toBe(nombre);
  });

  it('los detalles están plegados y se despliegan con "Más detalles"', async () => {
    const boton = elemento().querySelector<HTMLButtonElement>('.details-toggle')!;
    expect(boton.getAttribute('aria-expanded')).toBe('false');
    expect(elemento().querySelector<HTMLElement>('#producto-detalles')!.hidden).toBe(true);

    boton.click();
    await fixture.whenStable();

    expect(boton.getAttribute('aria-expanded')).toBe('true');
    expect(elemento().querySelector<HTMLElement>('#producto-detalles')!.hidden).toBe(false);
  });

  it('envía cantidad con coma decimal, unidad y nota', async () => {
    escribir('#producto-nombre', 'Naranjas');
    escribir('#producto-cantidad', '1,5');
    escribir('#producto-unidad', 'KG');
    escribir('#producto-nota', ' De zumo ');
    await enviar();

    const peticion = http.expectOne('/api/grupos/7/listas/3/productos');
    expect(peticion.request.body).toEqual({ nombre: 'Naranjas', cantidad: 1.5, unidad: 'KG', nota: 'De zumo' });
    peticion.flush(respuesta({ nombre: 'Naranjas' }));
    await fixture.whenStable();

    // La unidad se mantiene para el siguiente producto; cantidad y nota se vacían.
    expect(elemento().querySelector<HTMLSelectElement>('#producto-unidad')!.value).toBe('KG');
    expect(elemento().querySelector<HTMLInputElement>('#producto-cantidad')!.value).toBe('');
    expect(elemento().querySelector<HTMLInputElement>('#producto-nota')!.value).toBe('');
  });

  it('sin nombre no envía nada y lo explica', async () => {
    escribir('#producto-nombre', '   ');
    await enviar();

    http.expectNone('/api/grupos/7/listas/3/productos');
    expect(elemento().querySelector('.field-error')?.textContent).toContain('Escribe qué hay que comprar.');
    expect(elemento().querySelector('#producto-nombre')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('una cantidad no válida abre los detalles y no envía nada', async () => {
    for (const [cantidad, error] of [
      ['0', 'mayor que cero'],
      ['abc', 'mayor que cero'],
      ['10000', 'no puede ser mayor que 9999'],
      ['1,2345', 'como mucho 3 decimales'],
    ]) {
      escribir('#producto-nombre', 'Leche');
      escribir('#producto-cantidad', cantidad);
      await enviar();

      expect(elemento().querySelector('#producto-cantidad-error')?.textContent).toContain(error);
      expect(elemento().querySelector<HTMLElement>('#producto-detalles')!.hidden).toBe(false);
    }
    http.expectNone('/api/grupos/7/listas/3/productos');
  });

  it('si ya está apuntado y sin comprar lo dice junto al nombre', async () => {
    escribir('#producto-nombre', 'Leche');
    await enviar();
    http
      .expectOne('/api/grupos/7/listas/3/productos')
      .flush({ detail: 'ya está apuntado' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(elemento().querySelector('.field-error')?.textContent).toContain('"Leche" ya está apuntado y sin comprar.');
    expect(elemento().querySelector<HTMLInputElement>('#producto-nombre')!.value).toBe('Leche');
    expect(anadidos).toEqual([]);
  });

  it('explica los demás errores de la API', async () => {
    escribir('#producto-nombre', 'Leche');
    await enviar();
    http.expectOne('/api/grupos/7/listas/3/productos').flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(elemento().querySelector('.form-error')?.textContent).toContain('No hemos podido añadir el producto');
  });
});
