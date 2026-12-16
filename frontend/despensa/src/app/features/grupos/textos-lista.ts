import { ListaResponse } from '../../core/models/lista';
import { UnidadMedida } from '../../core/models/producto';

/*
 * Textos y cálculos sobre una lista que comparten el inicio, la página del grupo y la página de la lista.
 */

const FORMATO_FECHA = new Intl.DateTimeFormat('es', { weekday: 'short', day: 'numeric', month: 'short' });
const FORMATO_CANTIDAD = new Intl.NumberFormat('es', { maximumFractionDigits: 3 });
const FORMATO_HORA = new Intl.DateTimeFormat('es', { hour: 'numeric', minute: '2-digit' });
const FORMATO_DIA = new Intl.DateTimeFormat('es', { day: 'numeric', month: 'short' });

/** Cómo se lee cada unidad detrás de la cantidad: en singular y en plural. */
const UNIDADES: Record<UnidadMedida, [string, string]> = {
  UNIDADES: ['ud.', 'uds.'],
  KG: ['kg', 'kg'],
  G: ['g', 'g'],
  L: ['L', 'L'],
  ML: ['ml', 'ml'],
  PAQUETES: ['paquete', 'paquetes'],
};

/** Lo que hace falta de una lista para contar sus productos: vale tanto la del grupo como la del inicio. */
type RecuentoLista = Pick<ListaResponse, 'productosTotales' | 'productosPendientes'>;

/** "1 producto", "3 productos". */
export function plural(cantidad: number, singular: string, plural: string): string {
  return `${cantidad} ${cantidad === 1 ? singular : plural}`;
}

/** "Hoy", "Mañana" o la fecha corta ("Sáb, 21 dic") de un evento. */
export function textoFechaEvento(fecha: string): string {
  const dia = fechaLocal(fecha);
  const dias = Math.round((dia.getTime() - hoy().getTime()) / 86_400_000);
  if (dias === 0) {
    return 'Hoy';
  }
  if (dias === 1) {
    return 'Mañana';
  }
  const texto = FORMATO_FECHA.format(dia);
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}

export function eventoPasado(lista: Pick<ListaResponse, 'fechaEvento'>): boolean {
  return !!lista.fechaEvento && fechaLocal(lista.fechaEvento) < hoy();
}

/** "Sin productos todavía", "Todo comprado (3 productos)" o "2 por comprar de 5". */
export function textoProductos(lista: RecuentoLista): string {
  if (lista.productosTotales === 0) {
    return 'Sin productos todavía';
  }
  if (lista.productosPendientes === 0) {
    return `Todo comprado (${plural(lista.productosTotales, 'producto', 'productos')})`;
  }
  return `${lista.productosPendientes} por comprar de ${lista.productosTotales}`;
}

/** Porcentaje comprado, para la barra de progreso. */
export function porcentajeComprado(lista: RecuentoLista): number {
  if (lista.productosTotales === 0) {
    return 0;
  }
  return Math.round(((lista.productosTotales - lista.productosPendientes) / lista.productosTotales) * 100);
}

/** "2 kg", "1 ud.", "1,5 L"; vacío si el producto no lleva cantidad. */
export function textoCantidad(producto: { cantidad: number | null; unidad: UnidadMedida | null }): string {
  if (producto.cantidad === null) {
    return '';
  }
  const [singular, plural] = UNIDADES[producto.unidad ?? 'UNIDADES'];
  return `${FORMATO_CANTIDAD.format(producto.cantidad)} ${producto.cantidad === 1 ? singular : plural}`;
}

/** Las fechas de evento llegan como "AAAA-MM-DD": se leen en hora local para no cambiar de día. */
/**
 * Cuándo se compró algo, para leerlo detrás de "Comprado por Ana": "hoy a las 18:40",
 * "ayer a las 9:05" o "el 12 dic". La API manda la fecha y hora locales, sin zona.
 */
export function textoMomentoCompra(fechaHora: string, ahora = new Date()): string {
  const momento = new Date(fechaHora);
  const dia = new Date(momento.getFullYear(), momento.getMonth(), momento.getDate());
  const hoyMismo = new Date(ahora.getFullYear(), ahora.getMonth(), ahora.getDate());
  const dias = Math.round((hoyMismo.getTime() - dia.getTime()) / 86_400_000);
  if (dias === 0) {
    return `hoy a las ${FORMATO_HORA.format(momento)}`;
  }
  if (dias === 1) {
    return `ayer a las ${FORMATO_HORA.format(momento)}`;
  }
  return `el ${FORMATO_DIA.format(momento)}`;
}

function fechaLocal(fecha: string): Date {
  const [anio, mes, dia] = fecha.split('-').map(Number);
  return new Date(anio, mes - 1, dia);
}

function hoy(): Date {
  const ahora = new Date();
  return new Date(ahora.getFullYear(), ahora.getMonth(), ahora.getDate());
}
