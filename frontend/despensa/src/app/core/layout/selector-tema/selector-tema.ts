import { Component, inject } from '@angular/core';
import { PREFERENCIAS_TEMA, PreferenciaTema, TemaService } from '../../services/tema.service';

interface OpcionTema {
	valor: PreferenciaTema;
	etiqueta: string;
	icono: string;
}

/** Clase del catálogo de iconos (styles.css) que corresponde a cada opción. */
const ICONOS: Record<PreferenciaTema, string> = {
	claro: 'icono--light-mode',
	oscuro: 'icono--dark-mode',
	sistema: 'icono--contrast',
};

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
		icono: ICONOS[valor],
	}));

	protected readonly nombreGrupo = 'tema';
}
