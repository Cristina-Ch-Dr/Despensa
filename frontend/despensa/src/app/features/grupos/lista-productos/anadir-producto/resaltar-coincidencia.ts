/** Un nombre partido en tres para poder resaltar el trozo que coincide con lo escrito. */
export interface PartesResaltadas {
  antes: string;
  coincide: string;
  despues: string;
}

/** En minúsculas, sin tildes y sin espacios de más, igual que compara la API. */
export function normalizarBusqueda(texto: string): string {
  return quitarTildes(texto).trim().replace(/\s+/g, ' ').toLowerCase();
}

/**
 * Busca lo escrito al principio del nombre o al principio de una de sus palabras, como hace la API, sin
 * distinguir tildes ni mayúsculas: con "plat" en "Plátanos" resalta "Plát". Si no lo encuentra, todo el
 * nombre queda en `antes` y no se resalta nada.
 */
export function resaltarCoincidencia(nombre: string, texto: string): PartesResaltadas {
  const sinResaltar = { antes: nombre, coincide: '', despues: '' };
  const busqueda = normalizarBusqueda(texto);
  // Se normaliza letra a letra para que cada posición siga señalando la misma letra del nombre original.
  const letras = Array.from(nombre, (letra) => quitarTildes(letra).toLowerCase());
  if (!busqueda || letras.some((letra) => letra.length !== 1)) {
    return sinResaltar;
  }
  const normalizado = letras.join('');
  const inicio = normalizado.startsWith(busqueda) ? 0 : inicioDePalabra(normalizado, busqueda);
  if (inicio < 0) {
    return sinResaltar;
  }
  const caracteres = Array.from(nombre);
  const fin = inicio + busqueda.length;
  return {
    antes: caracteres.slice(0, inicio).join(''),
    coincide: caracteres.slice(inicio, fin).join(''),
    despues: caracteres.slice(fin).join(''),
  };
}

/** Dónde empieza la primera palabra (que no sea la primera) que empieza por la búsqueda, o -1. */
function inicioDePalabra(texto: string, busqueda: string): number {
  const posicion = texto.indexOf(` ${busqueda}`);
  return posicion < 0 ? -1 : posicion + 1;
}

function quitarTildes(texto: string): string {
  return texto.normalize('NFD').replace(/\p{M}/gu, '');
}
