import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../services/auth.service';
import { SelectorTema } from '../selector-tema/selector-tema';

@Component({
	imports: [RouterLink, RouterLinkActive, RouterOutlet, SelectorTema],
	selector: 'app-layout',
	styleUrl: './app-layout.css',
	templateUrl: './app-layout.html',
})
export class AppLayout {
	private readonly authService = inject(AuthService);
	private readonly router = inject(Router);

	protected readonly navigationItems = [
		{ label: 'Inicio', route: '/app', icono: 'icono--inicio', exact: true },
		{ label: 'Grupos', route: '/app/grupos', icono: 'icono--grupos', exact: false },
		{ label: 'Amigos', route: '/app/amigos', icono: 'icono--amigos', exact: false },
	] as const;

	protected logout(): void {
		this.authService.logout();
		void this.router.navigateByUrl('/login');
	}
}
