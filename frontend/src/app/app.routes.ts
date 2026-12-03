import { Routes } from '@angular/router';

import { authGuard, loginGuard, roleGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [loginGuard],
    loadComponent: () => import('./features/login/login.page').then((m) => m.LoginPage),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'panel' },
      {
        path: 'panel',
        loadComponent: () => import('./features/panel/panel.page').then((m) => m.PanelPage),
      },
      {
        path: 'pos',
        canActivate: [roleGuard(['ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'])],
        loadComponent: () => import('./features/pos/pos.page').then((m) => m.PosPage),
      },
      {
        path: 'correos',
        canActivate: [roleGuard(['ADMINISTRADOR', 'ESPECIAL'])],
        loadComponent: () => import('./features/email/email.page').then((m) => m.EmailPage),
      },
      {
        path: 'agente',
        loadComponent: () => import('./features/agente/agente.page').then((m) => m.AgentePage),
      },
      {
        path: 'usuarios',
        canActivate: [roleGuard(['ADMINISTRADOR'])],
        loadComponent: () =>
          import('./features/usuarios/usuarios.page').then((m) => m.UsuariosPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
