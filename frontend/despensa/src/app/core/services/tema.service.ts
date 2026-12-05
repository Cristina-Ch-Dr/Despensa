import { DOCUMENT } from '@angular/common';
import { Injectable, inject, signal } from '@angular/core';

/** Preferencia de tema elegida por el usuario. "sistema" sigue al sistema operativo. */
export type PreferenciaTema = 'claro' | 'oscuro' | 'sistema';

export const PREFERENCIAS_TEMA: readonly PreferenciaTema[] = ['claro', 'oscuro', 'sistema'];

/**
 * Guarda y aplica el tema de la app. La preferencia se recuerda en localStorage y se
 * refleja en el atributo data-theme de <html>, del que cuelgan los colores de styles.css.
 * Sin atributo, los colores siguen a prefers-color-scheme.
 *
 * index.html lee la misma clave antes de pintar la página para evitar un destello del tema equivocado.
 */
@Injectable({ providedIn: 'root' })
export class TemaService {
	static readonly STORAGE_KEY = 'despensa_tema';

	private readonly document = inject(DOCUMENT);
	private readonly preferenciaActual = signal<PreferenciaTema>(TemaService.leerPreferenciaGuardada());

	readonly preferencia = this.preferenciaActual.asReadonly();

	constructor() {
		this.aplicar(this.preferenciaActual());
	}

	cambiar(preferencia: PreferenciaTema): void {
		try {
			if (preferencia === 'sistema') {
				localStorage.removeItem(TemaService.STORAGE_KEY);
			} else {
				localStorage.setItem(TemaService.STORAGE_KEY, preferencia);
			}
		} catch {
			// Sin almacenamiento la elección dura mientras la pestaña siga abierta.
		}
		this.preferenciaActual.set(preferencia);
		this.aplicar(preferencia);
	}

	private aplicar(preferencia: PreferenciaTema): void {
		const raiz = this.document.documentElement;
		if (preferencia === 'sistema') {
			raiz.removeAttribute('data-theme');
		} else {
			raiz.setAttribute('data-theme', preferencia === 'oscuro' ? 'dark' : 'light');
		}
	}

	private static leerPreferenciaGuardada(): PreferenciaTema {
		try {
			const guardada = localStorage.getItem(TemaService.STORAGE_KEY);
			return guardada === 'claro' || guardada === 'oscuro' ? guardada : 'sistema';
		} catch {
			return 'sistema';
		}
	}
}
