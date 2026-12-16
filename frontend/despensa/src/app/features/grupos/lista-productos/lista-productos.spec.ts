import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { GrupoResponse } from '../../../core/models/grupo';
import { ListaResponse } from '../../../core/models/lista';
import { ProductoResponse } from '../../../core/models/producto';
import { AuthService } from '../../../core/services/auth.service';
import { AvisosService } from '../../../core/services/avisos.service';
import { ListaProductos } from './lista-productos';

const ana = { usuarioId: 1, nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' };
const bea = { usuarioId: 2, nombre: 'Bea', apellidos: 'Martín', email: 'bea@example.com' };

const casa: GrupoResponse = {
  grupoId: 7,
  nombre: 'Casa',
  descripcion: null,
  fechaCreacion: '2026-12-01T10:00:00',
  miembros: [ana, bea],
  numeroListas: 1,
};

const compraSemanal: ListaResponse = {
  listaId: 3,
  grupoId: 7,
  nombre: 'Compra semanal',
  descripcion: 'Lo de siempre',
  tipo: 'COMPRA',
  fechaEvento: null,
  fechaCreacion: '2026-12-02T10:00:00',
  productosTotales: 3,
  productosPendientes: 2,
  anclada: false,
};

function producto(datos: Partial<ProductoResponse>): ProductoResponse {
  return {
    productoId: 1,
    listaId: 3,
    nombre: 'Leche',
    cantidad: null,
    unidad: null,
    nota: null,
    comprado: false,
    creadoPor: ana,
    compradoPor: null,
    fechaCreacion: '2026-12-02T10:00:00',
    fechaCompra: null,
    ...datos,
  };
}

const productosIniciales = [
  producto({ productoId: 1, nombre: 'Naranjas', cantidad: 1.5, unidad: 'KG', nota: 'De zumo' }),
  producto({ productoId: 2, nombre: 'Huevos', cantidad: 12, unidad: 'UNIDADES', creadoPor: bea }),
  producto({ productoId: 3, nombre: 'Pan', comprado: true, compradoPor: bea, fechaCompra: '2026-12-03T09:00:00' }),
];

describe('ListaProductos', () => {
  let fixture: ComponentFixture<ListaProductos>;
  let http: HttpTestingController;

  async function abrir(params: Record<string, string> = { grupoId: '7', listaId: '3' }): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [ListaProductos],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap(params)) } },
        { provide: AuthService, useValue: { usuario: () => ana } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ListaProductos);
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  }

  afterEach(() => http.verify());

  async function cargar(productos: ProductoResponse[] = productosIniciales, lista = compraSemanal): Promise<void> {
    http.expectOne('/api/grupos/7').flush(casa);
    http.expectOne('/api/grupos/7/listas/3').flush(lista);
    http.expectOne('/api/grupos/7/listas/3/productos').flush(productos);
    await fixture.whenStable();
  }

  /** forkJoin cancela las otras peticiones en cuanto falla una: se retiran sin responderlas. */
  function descartarCanceladas(): void {
    http.match(() => true);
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

  function nombres(selector: string): string[] {
    return [...elemento().querySelectorAll(`${selector} .product__name`)].map((nombre) => nombre.textContent ?? '');
  }

  it('deja la barra para añadir productos al final de la página, después de los productos', async () => {
    await abrir();
    await cargar();

    const pagina = elemento().querySelector('.list-page')!;
    expect(pagina.lastElementChild?.classList).toContain('composer');
    expect(pagina.querySelector('.composer app-anadir-producto')).not.toBeNull();
  });

  it('muestra la lista con lo que queda por comprar separado de lo comprado', async () => {
    await abrir();
    await cargar();

    expect(elemento().querySelector('h1')?.textContent).toBe('Compra semanal');
    expect(texto()).toContain('Lo de siempre');
    expect(texto()).toContain('2 por comprar de 3');
    expect(elemento().querySelector('.back-link')?.getAttribute('href')).toBe('/app/grupos/7');
    expect(elemento().querySelector('.back-link')?.textContent).toContain('Casa');

    expect(nombres('.products:not(.products--bought)')).toEqual(['Naranjas', 'Huevos']);
    expect(nombres('.products--bought')).toEqual(['Pan']);

    const [naranjas, huevos] = elemento().querySelectorAll('.products:not(.products--bought) .product');
    expect(naranjas.querySelector('.product__qty')?.textContent).toBe('1,5 kg');
    expect(naranjas.textContent).toContain('De zumo');
    expect(naranjas.textContent).toContain('Añadido por ti');
    expect(huevos.querySelector('.product__qty')?.textContent).toBe('12 uds.');
    expect(huevos.textContent).toContain('Añadido por Bea');
    expect(elemento().querySelector('.products--bought')?.textContent).toContain('Comprado por Bea');
  });

  it('invita a apuntar lo primero si la lista está vacía y no muestra la sección de comprados', async () => {
    await abrir();
    await cargar([], { ...compraSemanal, productosTotales: 0, productosPendientes: 0 });

    expect(texto()).toContain('La lista está vacía');
    expect(texto()).toContain('Sin productos todavía');
    expect(elemento().querySelector('.products--bought')).toBeNull();
  });

  it('dice que no queda nada por comprar cuando todo está comprado', async () => {
    await abrir();
    await cargar([productosIniciales[2]], { ...compraSemanal, productosTotales: 1, productosPendientes: 0 });

    expect(texto()).toContain('No queda nada por comprar');
    expect(texto()).toContain('Todo comprado (1 producto)');
  });

  it('muestra el evento con su fecha', async () => {
    await abrir();
    await cargar([], { ...compraSemanal, tipo: 'EVENTO', fechaEvento: '2020-06-21', productosTotales: 0 });

    expect(elemento().querySelector('.list-tag--event')).not.toBeNull();
    expect(elemento().querySelector('.list-date--past')).not.toBeNull();
  });

  it('añade el producto nuevo al final de lo pendiente y actualiza el recuento', async () => {
    await abrir();
    await cargar();

    const input = elemento().querySelector<HTMLInputElement>('#producto-nombre')!;
    input.value = 'Café';
    input.dispatchEvent(new Event('input'));
    elemento().querySelector<HTMLFormElement>('.add-product')!.dispatchEvent(new Event('submit'));
    http
      .expectOne({ method: 'POST', url: '/api/grupos/7/listas/3/productos' })
      .flush(producto({ productoId: 9, nombre: 'Café' }));
    await fixture.whenStable();

    expect(nombres('.products:not(.products--bought)')).toEqual(['Naranjas', 'Huevos', 'Café']);
    expect(texto()).toContain('3 por comprar de 4');
    expect(avisosVisibles()).toEqual(['"Café" añadido a la lista.']);
  });

  function toggle(nombre: string): HTMLButtonElement {
    const fila = [...elemento().querySelectorAll('.product')].find(
      (actual) => actual.querySelector('.product__name')?.textContent === nombre,
    );
    return fila!.querySelector<HTMLButtonElement>('.product__toggle')!;
  }

  it('al tocar un producto lo pasa a comprados al momento y se queda con lo que responde la API', async () => {
    await abrir();
    await cargar();

    toggle('Naranjas').click();
    await fixture.whenStable();

    // Antes de que responda la API ya está en Comprados, el primero, comprado por la persona de la sesión.
    expect(nombres('.products:not(.products--bought)')).toEqual(['Huevos']);
    expect(nombres('.products--bought')).toEqual(['Naranjas', 'Pan']);
    expect(toggle('Naranjas').getAttribute('aria-checked')).toBe('true');
    expect(toggle('Naranjas').getAttribute('aria-busy')).toBe('true');
    expect(toggle('Naranjas').textContent).toContain('Comprado por ti hoy a las');
    expect(texto()).toContain('1 por comprar de 3');

    // Un segundo toque mientras tanto no manda otra petición.
    toggle('Naranjas').click();
    http
      .expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3/productos/1/comprado' })
      .flush({ ...productosIniciales[0], comprado: true, compradoPor: ana, fechaCompra: '2026-12-04T18:40:00' });
    await fixture.whenStable();

    expect(toggle('Naranjas').getAttribute('aria-busy')).toBeNull();
    expect(nombres('.products--bought')).toEqual(['Naranjas', 'Pan']);
    expect(avisosVisibles()).toEqual([]);
  });

  it('al tocar algo comprado lo devuelve a su sitio en lo pendiente', async () => {
    await abrir();
    await cargar([
      producto({ productoId: 1, nombre: 'Naranjas', fechaCreacion: '2026-12-02T10:00:00' }),
      producto({ productoId: 2, nombre: 'Huevos', fechaCreacion: '2026-12-02T12:00:00' }),
      producto({
        productoId: 3,
        nombre: 'Pan',
        fechaCreacion: '2026-12-02T11:00:00',
        comprado: true,
        compradoPor: bea,
        fechaCompra: '2026-12-03T09:00:00',
      }),
    ]);

    toggle('Pan').click();
    await fixture.whenStable();
    expect(nombres('.products:not(.products--bought)')).toEqual(['Naranjas', 'Pan', 'Huevos']);
    expect(elemento().querySelector('.products--bought')).toBeNull();

    http
      .expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3/productos/3/comprado' })
      .flush(producto({ productoId: 3, nombre: 'Pan', fechaCreacion: '2026-12-02T11:00:00' }));
    await fixture.whenStable();
    expect(texto()).toContain('3 por comprar de 3');
  });

  it('si la API no deja marcarlo, lo devuelve a donde estaba y explica el motivo junto a la lista', async () => {
    await abrir();
    await cargar();

    toggle('Pan').click();
    http
      .expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3/productos/3/comprado' })
      .flush(null, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(nombres('.products--bought')).toEqual(['Pan']);
    expect(elemento().querySelector('.action-error')?.textContent).toContain('"Pan" ya vuelve a estar apuntado');

    toggle('Huevos').click();
    await fixture.whenStable();
    expect(elemento().querySelector('.action-error')).toBeNull();
    http
      .expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3/productos/2/comprado' })
      .flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();
    expect(nombres('.products:not(.products--bought)')).toEqual(['Naranjas', 'Huevos']);
    expect(texto()).toContain('No hemos podido marcar "Huevos" como comprado');
  });

  it('si alguien ya lo había quitado, desaparece de la lista', async () => {
    await abrir();
    await cargar();

    toggle('Huevos').click();
    http
      .expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3/productos/2/comprado' })
      .flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(nombres('.product')).toEqual(['Naranjas', 'Pan']);
    expect(texto()).toContain('"Huevos" ya no está en la lista');
  });

  it('el lápiz abre el diálogo de editar y lo guardado se ve en la lista con un aviso', async () => {
    HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) {
      this.setAttribute('open', '');
    };
    HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) {
      this.removeAttribute('open');
      this.dispatchEvent(new Event('close'));
    };
    await abrir();
    await cargar();

    const lapiz = elemento().querySelector<HTMLButtonElement>('#editar-producto-2')!;
    expect(lapiz.getAttribute('aria-label')).toBe('Editar o quitar Huevos');
    lapiz.click();
    await fixture.whenStable();
    expect(elemento().querySelector('app-dialogo-producto dialog[open]')).not.toBeNull();

    elemento().querySelector<HTMLFormElement>('#product-form')!.dispatchEvent(new Event('submit'));
    http
      .expectOne({ method: 'PUT', url: '/api/grupos/7/listas/3/productos/2' })
      .flush({ ...productosIniciales[1], nombre: 'Huevos camperos' });
    await fixture.whenStable();

    expect(elemento().querySelector('app-dialogo-producto')).toBeNull();
    expect(nombres('.products:not(.products--bought)')).toEqual(['Naranjas', 'Huevos camperos']);
    expect(avisosVisibles()).toEqual(['Cambios guardados en "Huevos camperos".']);
  });

  it('vacía los comprados tras confirmarlo y actualiza el recuento', async () => {
    await abrir();
    await cargar();

    const vaciar = [...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === 'Vaciar comprados')!;
    vaciar.click();
    await fixture.whenStable();
    expect(texto()).toContain('¿Quitar el producto comprado?');

    const confirmar = [...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === 'Sí, vaciar')!;
    confirmar.click();
    http.expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3/productos/comprados' }).flush(null);
    await fixture.whenStable();

    expect(elemento().querySelector('.products--bought')).toBeNull();
    expect(texto()).toContain('2 por comprar de 2');
    expect(avisosVisibles()).toEqual(['Quitado 1 producto comprado.']);
  });

  it('si no se puede vaciar, lo dice dentro de la confirmación y no quita nada', async () => {
    await abrir();
    await cargar();

    [...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === 'Vaciar comprados')!.click();
    await fixture.whenStable();
    [...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === 'Sí, vaciar')!.click();
    http
      .expectOne({ method: 'DELETE', url: '/api/grupos/7/listas/3/productos/comprados' })
      .flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(elemento().querySelector('.clear-confirm')?.textContent).toContain('No hemos podido vaciar los comprados');
    expect(nombres('.products--bought')).toEqual(['Pan']);
    [...elemento().querySelectorAll('button')].find((b) => b.textContent?.trim() === 'No, dejarlos')!.click();
    await fixture.whenStable();
    expect(elemento().querySelector('.clear-confirm')).toBeNull();
  });

  it('si no es miembro del grupo lo explica y ofrece volver a Mis grupos', async () => {
    await abrir();
    http.expectOne('/api/grupos/7').flush(null, { status: 403, statusText: 'Forbidden' });
    descartarCanceladas();
    await fixture.whenStable();

    expect(texto()).toContain('No formas parte de este grupo');
    expect(elemento().querySelector('.error-state a')?.getAttribute('href')).toBe('/app/grupos');
  });

  it('si la lista no existe ofrece volver al grupo', async () => {
    await abrir();
    http.expectOne('/api/grupos/7/listas/3').flush(null, { status: 404, statusText: 'Not Found' });
    descartarCanceladas();
    await fixture.whenStable();

    expect(texto()).toContain('Esta lista no existe o se ha borrado.');
    expect(elemento().querySelector('.error-state a')?.getAttribute('href')).toBe('/app/grupos/7');
  });

  it('permite reintentar si falla la carga por otro motivo', async () => {
    await abrir();
    http.expectOne('/api/grupos/7').flush(null, { status: 500, statusText: 'Server Error' });
    descartarCanceladas();
    await fixture.whenStable();

    expect(texto()).toContain('No hemos podido cargar la lista');
    elemento().querySelector<HTMLButtonElement>('.error-state button')!.click();
    await cargar();

    expect(elemento().querySelector('h1')?.textContent).toBe('Compra semanal');
  });

  it('no pide nada a la API si los ids no son válidos', async () => {
    await abrir({ grupoId: '7', listaId: 'abc' });

    http.expectNone(() => true);
    expect(texto()).toContain('Esta lista no existe');
  });
});
