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
