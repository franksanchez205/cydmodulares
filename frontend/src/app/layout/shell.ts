import { Component, DestroyRef, computed, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs/operators';

import { Perfil } from '../core/auth/auth.models';
import { AuthService } from '../core/auth/auth.service';

interface ModuloNav {
  numero: string;
  etiqueta: string;
  ruta: string;
  perfiles: Perfil[];
}

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly sesion = this.auth.sesion;
  readonly iniciales = this.auth.iniciales;
  readonly anio = new Date().getFullYear();

  private readonly modulos: ModuloNav[] = [
    { numero: '01', etiqueta: 'Panel', ruta: '/panel', perfiles: ['ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'] },
    { numero: '02', etiqueta: 'Punto de venta', ruta: '/pos', perfiles: ['ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'] },
    { numero: '03', etiqueta: 'Correos', ruta: '/correos', perfiles: ['ADMINISTRADOR', 'ESPECIAL'] },
    { numero: '04', etiqueta: 'Agente', ruta: '/agente', perfiles: ['ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'] },
    { numero: '05', etiqueta: 'Usuarios', ruta: '/usuarios', perfiles: ['ADMINISTRADOR'] },
  ];

  readonly modulosVisibles = computed(() => {
    const perfil = this.auth.perfil();
    if (!perfil) {
      return [];
    }
    return this.modulos.filter((modulo) => modulo.perfiles.includes(perfil));
  });

  readonly perfilEtiqueta = computed(() => {
    switch (this.auth.perfil()) {
      case 'ADMINISTRADOR':
        return 'Administrador';
      case 'ESPECIAL':
        return 'Especialista';
      default:
        return 'Vendedor';
    }
  });

  constructor() {
    this.router.events
      .pipe(
        filter((evento) => evento instanceof NavigationEnd),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(() => requestAnimationFrame(() => this.revelarModuloActivo()));
  }

  salir(): void {
    this.auth.logout();
  }

  private revelarModuloActivo(): void {
    const lista = document.querySelector<HTMLElement>('.navegacion ul');
    const activo = lista?.querySelector<HTMLElement>('a.activo');
    if (!lista || !activo || lista.scrollWidth <= lista.clientWidth) {
      return;
    }
    const cajaLista = lista.getBoundingClientRect();
    const cajaActivo = activo.getBoundingClientRect();
    const desplazamiento = cajaActivo.left - cajaLista.left - (cajaLista.width - cajaActivo.width) / 2;
    const reducido = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    lista.scrollTo({ left: lista.scrollLeft + desplazamiento, behavior: reducido ? 'auto' : 'smooth' });
  }
}
