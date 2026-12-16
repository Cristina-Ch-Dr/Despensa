import { UnidadMedida } from '../../../core/models/producto';

/*
 * Reglas del formulario de un producto que comparten la barra de añadir y el diálogo de editar.
 * Son los mismos límites que la API: así el error se ve antes de enviar.
 */

export const MAX_NOMBRE = 100;
export const MAX_NOTA = 255;
export const MAX_CANTIDAD = 9999;

/** Unidades en el orden del desplegable, con el texto que ve el usuario. */
export const OPCIONES_UNIDAD: readonly { valor: UnidadMedida; texto: string }[] = [
  { valor: 'UNIDADES', texto: 'Unidades' },
  { valor: 'KG', texto: 'kg' },
  { valor: 'G', texto: 'g' },
  { valor: 'L', texto: 'L' },
  { valor: 'ML', texto: 'ml' },
  { valor: 'PAQUETES', texto: 'Paquetes' },
];

/** Sin espacios de más, igual que hace la API: " Leche  entera " es "Leche entera". */
export function normalizarNombre(nombre: string): string {
  return nombre.trim().replace(/\s+/g, ' ');
}

/** Cantidad leída del campo de texto: null si está vacío, el número si es válido o el error que mostrar. */
export type CantidadLeida = { valor: number | null; error: '' } | { valor: undefined; error: string };

/** Admite coma o punto decimal ("1,5" o "1.5"). */
export function leerCantidad(texto: string): CantidadLeida {
  const limpio = texto.trim().replace(',', '.');
  if (!limpio) {
    return { valor: null, error: '' };
  }
  const valor = Number(limpio);
  if (!Number.isFinite(valor) || valor <= 0) {
    return { valor: undefined, error: 'La cantidad debe ser un número mayor que cero.' };
  }
  if (valor > MAX_CANTIDAD) {
    return { valor: undefined, error: `La cantidad no puede ser mayor que ${MAX_CANTIDAD}.` };
  }
  if (!/^\d+(\.\d{1,3})?$/.test(limpio)) {
    return { valor: undefined, error: 'La cantidad admite como mucho 3 decimales.' };
  }
  return { valor, error: '' };
}
