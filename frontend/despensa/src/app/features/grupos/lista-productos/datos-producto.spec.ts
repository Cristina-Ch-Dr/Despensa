import { leerCantidad, normalizarNombre } from './datos-producto';

describe('datos-producto', () => {
  it('normaliza el nombre como la API', () => {
    expect(normalizarNombre('  Leche   entera ')).toBe('Leche entera');
  });

  it('lee la cantidad con coma o punto y la deja vacía si no hay', () => {
    expect(leerCantidad('')).toEqual({ valor: null, error: '' });
    expect(leerCantidad(' 1,5 ')).toEqual({ valor: 1.5, error: '' });
    expect(leerCantidad('0.250')).toEqual({ valor: 0.25, error: '' });
  });

  it('explica por qué una cantidad no vale', () => {
    expect(leerCantidad('0').error).toBe('La cantidad debe ser un número mayor que cero.');
    expect(leerCantidad('dos').error).toBe('La cantidad debe ser un número mayor que cero.');
    expect(leerCantidad('10000').error).toBe('La cantidad no puede ser mayor que 9999.');
    expect(leerCantidad('1,2345').error).toBe('La cantidad admite como mucho 3 decimales.');
  });
});
