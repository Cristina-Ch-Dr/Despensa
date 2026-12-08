import { ListaResponse } from '../../core/models/lista';

/*
 * Textos y cálculos sobre una lista que comparten la página del grupo y la página de la lista.
 */

const FORMATO_FECHA = new Intl.DateTimeFormat('es', { weekday: 'short', day: 'numeric', month: 'short' });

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

export function eventoPasado(lista: ListaResponse): boolean {
  return !!lista.fechaEvento && fechaLocal(lista.fechaEvento) < hoy();
}

/** "Sin productos todavía", "Todo comprado (3 productos)" o "2 por comprar de 5". */
export function textoProductos(lista: ListaResponse): string {
  if (lista.productosTotales === 0) {
    return 'Sin productos todavía';
  }
  if (lista.productosPendientes === 0) {
    return `Todo comprado (${plural(lista.productosTotales, 'producto', 'productos')})`;
  }
  return `${lista.productosPendientes} por comprar de ${lista.productosTotales}`;
}

/** Porcentaje comprado, para la barra de progreso. */
export function porcentajeComprado(lista: ListaResponse): number {
  if (lista.productosTotales === 0) {
    return 0;
  }
  return Math.round(((lista.productosTotales - lista.productosPendientes) / lista.productosTotales) * 100);
}

/** Las fechas de evento llegan como "AAAA-MM-DD": se leen en hora local para no cambiar de día. */
function fechaLocal(fecha: string): Date {
  const [anio, mes, dia] = fecha.split('-').map(Number);
  return new Date(anio, mes - 1, dia);
}

function hoy(): Date {
  const ahora = new Date();
  return new Date(ahora.getFullYear(), ahora.getMonth(), ahora.getDate());
}
