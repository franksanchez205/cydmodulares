import { Routes } from '@angular/router';

import { authGuard, loginGuard, roleGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    title: 'Iniciar sesión · CYD Modulares',
    canActivate: [loginGuard],
    loadComponent: () => import('./features/login/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'recuperar',
    title: 'Recuperar contraseña · CYD Modulares',
    loadComponent: () =>
      import('./features/auth/forgot-password/forgot-password.page').then(
        (m) => m.ForgotPasswordPage,
      ),
  },
  {
    path: 'restablecer',
    title: 'Restablecer contraseña · CYD Modulares',
    loadComponent: () =>
      import('./features/auth/reset-password/reset-password.page').then(
        (m) => m.ResetPasswordPage,
      ),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'panel' },
      {
        path: 'panel',
        title: 'Panel · CYD Modulares',
        loadComponent: () => import('./features/panel/panel.page').then((m) => m.PanelPage),
      },
      {
        path: 'pos',
        title: 'Punto de venta · CYD Modulares',
        canActivate: [roleGuard(['ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'])],
        loadComponent: () => import('./features/pos/pos.page').then((m) => m.PosPage),
      },
      {
        path: 'correos',
        title: 'Correos · CYD Modulares',
        canActivate: [roleGuard(['ADMINISTRADOR', 'ESPECIAL'])],
        loadComponent: () => import('./features/email/email.page').then((m) => m.EmailPage),
      },
      {
        path: 'agente',
        title: 'Agente · CYD Modulares',
        loadComponent: () => import('./features/agente/agente.page').then((m) => m.AgentePage),
      },
      {
        path: 'usuarios',
        title: 'Usuarios · CYD Modulares',
        canActivate: [roleGuard(['ADMINISTRADOR'])],
        loadComponent: () =>
          import('./features/usuarios/usuarios.page').then((m) => m.UsuariosPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
