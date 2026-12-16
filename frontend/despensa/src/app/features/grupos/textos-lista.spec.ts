import { textoMomentoCompra } from './textos-lista';

describe('textoMomentoCompra', () => {
  const ahora = new Date(2026, 11, 15, 20, 0);

  it('dice la hora si fue hoy o ayer', () => {
    expect(textoMomentoCompra('2026-12-15T18:40:12.123', ahora)).toBe('hoy a las 18:40');
    expect(textoMomentoCompra('2026-12-14T09:05:00', ahora)).toBe('ayer a las 9:05');
  });

  it('dice el día si fue antes', () => {
    expect(textoMomentoCompra('2026-12-12T09:05:00', ahora)).toBe('el 12 dic');
  });
});
