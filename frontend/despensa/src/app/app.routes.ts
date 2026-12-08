import { Routes } from '@angular/router';
import { authGuard, invitadoGuard } from './core/auth/auth.guards';

export const routes: Routes = [
	{
		path: 'app',
		canMatch: [authGuard],
		loadComponent: () => import('./core/layout/app-layout/app-layout').then((module) => module.AppLayout),
		children: [
			{
				path: '',
				pathMatch: 'full',
				loadComponent: () => import('./features/home/home').then((module) => module.Home),
			},
			{
				path: 'grupos',
				loadComponent: () => import('./features/grupos/grupos').then((module) => module.Grupos),
			},
			{
				path: 'grupos/:grupoId',
				loadComponent: () =>
					import('./features/grupos/listas-grupo/listas-grupo').then((module) => module.ListasGrupo),
			},
			{
				path: 'grupos/:grupoId/listas/:listaId',
				loadComponent: () =>
					import('./features/grupos/lista-productos/lista-productos').then((module) => module.ListaProductos),
			},
			{
				path: 'amigos/solicitudes',
				loadComponent: () => import('./features/amigos/solicitudes/solicitudes').then((module) => module.Solicitudes),
			},
			{
				path: 'amigos',
				loadComponent: () => import('./features/amigos/amigos').then((module) => module.Amigos),
			},
		],
	},
	{
		path: 'login',
		canMatch: [invitadoGuard],
		loadComponent: () => import('./features/auth/login/login').then((module) => module.Login),
	},
	{
		path: 'register',
		canMatch: [invitadoGuard],
		loadComponent: () => import('./features/auth/register/register').then((module) => module.Register),
	},
	{ path: '', pathMatch: 'full', redirectTo: 'login' },
	{ path: '**', redirectTo: 'login' },
];
