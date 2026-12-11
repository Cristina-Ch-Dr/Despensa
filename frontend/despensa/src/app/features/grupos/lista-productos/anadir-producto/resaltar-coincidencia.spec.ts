import { normalizarBusqueda, resaltarCoincidencia } from './resaltar-coincidencia';

describe('resaltarCoincidencia', () => {
  it('resalta el principio del nombre sin distinguir tildes ni mayúsculas', () => {
    expect(resaltarCoincidencia('Plátanos', ' PLAT ')).toEqual({ antes: '', coincide: 'Plát', despues: 'anos' });
  });

  it('resalta el principio de otra palabra', () => {
    expect(resaltarCoincidencia('Pimienta y sal', 'sal')).toEqual({ antes: 'Pimienta y ', coincide: 'sal', despues: '' });
  });

  it('no resalta coincidencias en mitad de una palabra', () => {
    expect(resaltarCoincidencia('Ensalada', 'sal')).toEqual({ antes: 'Ensalada', coincide: '', despues: '' });
  });

  it('con la ñ y textos con varias palabras', () => {
    expect(resaltarCoincidencia('Piña colada', 'pina  co')).toEqual({ antes: '', coincide: 'Piña co', despues: 'lada' });
  });

  it('normaliza igual que la API', () => {
    expect(normalizarBusqueda('  Leche   ENTERA  ')).toBe('leche entera');
    expect(normalizarBusqueda('Melón')).toBe('melon');
  });
});
