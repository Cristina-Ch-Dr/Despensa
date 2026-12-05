import { Component, inject } from '@angular/core';
import { PREFERENCIAS_TEMA, PreferenciaTema, TemaService } from '../../services/tema.service';

interface OpcionTema {
	valor: PreferenciaTema;
	etiqueta: string;
	icono: string;
}

/** Trazos de Material Symbols (24 px, viewBox 0 -960 960 960). Van en línea porque solo los usa este selector. */
const TRAZOS: Record<PreferenciaTema, string> = {
	claro: 'M480-280q-83 0-141.5-58.5T280-480q0-83 58.5-141.5T480-680q83 0 141.5 58.5T680-480q0 83-58.5 141.5T480-280ZM440-800v-120h80v120h-80Zm0 760v-120h80v120h-80Zm360-400v-80h120v80H800Zm-760 0v-80h120v80H40Zm708-252-56-56 70-72 58 56-72 72ZM212-140l-58-56 72-72 56 56-70 72Zm536 0-70-72 56-56 72 70-58 58ZM268-692l-72-70 56-58 72 72-56 56Z',
	oscuro: 'M480-120q-150 0-255-105T120-480q0-150 105-255t255-105q14 0 27.5 1t26.5 3q-41 29-65.5 75.5T444-660q0 90 63 153t153 63q55 0 101-24.5t75-65.5q2 13 3 26.5t1 27.5q0 150-105 255T480-120Z',
	sistema: 'M480-80q-83 0-156-31.5T197-197q-54-54-85.5-127T80-480q0-83 31.5-156T197-763q54-54 127-85.5T480-880q83 0 156 31.5T763-763q54 54 85.5 127T880-480q0 83-31.5 156T763-197q-54 54-127 85.5T480-80Zm40-83q119-15 199.5-104.5T800-480q0-123-80.5-212.5T520-797v634Zm-40 3v-640q-133 0-226.5 93.5T160-480q0 133 93.5 226.5T480-160Z',
};

/** Convierte un trazo en una URL de datos utilizable como máscara de la clase .icono. */
function iconoSvg(trazo: string): string {
	const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 -960 960 960"><path d="${trazo}"/></svg>`;
	return `url("data:image/svg+xml,${encodeURIComponent(svg)}")`;
}

const ETIQUETAS: Record<PreferenciaTema, string> = {
	claro: 'Claro',
	oscuro: 'Oscuro',
	sistema: 'Sistema',
};

/**
 * Selector Claro / Oscuro / Sistema. Son radios nativos, así que se maneja con el teclado
 * (flechas) sin código extra. En móvil solo se ven los iconos.
 */
@Component({
	selector: 'app-selector-tema',
	styleUrl: './selector-tema.css',
	templateUrl: './selector-tema.html',
})
export class SelectorTema {
	protected readonly tema = inject(TemaService);

	protected readonly opciones: readonly OpcionTema[] = PREFERENCIAS_TEMA.map((valor) => ({
		valor,
		etiqueta: ETIQUETAS[valor],
		icono: iconoSvg(TRAZOS[valor]),
	}));

	protected readonly nombreGrupo = 'tema';
}
