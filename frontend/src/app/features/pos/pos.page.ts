import { Component, computed, inject, signal } from '@angular/core';

import { AuthService } from '../../core/auth/auth.service';
import { CategoriasPanel } from './categorias/categorias.panel';
import { ClientesPanel } from './clientes/clientes.panel';
import { ProductosPanel } from './productos/productos.panel';
import { VentasPanel } from './ventas/ventas.panel';

type TabPos = 'ventas' | 'productos' | 'categorias' | 'clientes';

interface Tab {
  id: TabPos;
  etiqueta: string;
}

@Component({
  selector: 'app-pos-page',
  imports: [VentasPanel, ProductosPanel, CategoriasPanel, ClientesPanel],
  templateUrl: './pos.page.html',
  styleUrl: './pos.page.scss',
})
export class PosPage {
  private readonly auth = inject(AuthService);

  readonly activo = signal<TabPos>('ventas');

  readonly tabs = computed<Tab[]>(() => {
    const perfil = this.auth.perfil();
    if (perfil === 'ESPECIAL') {
      return [
        { id: 'productos', etiqueta: 'Productos' },
        { id: 'categorias', etiqueta: 'Categorías' },
      ];
    }
    return [
      { id: 'ventas', etiqueta: 'Ventas' },
      { id: 'productos', etiqueta: 'Productos' },
      { id: 'categorias', etiqueta: 'Categorías' },
      { id: 'clientes', etiqueta: 'Clientes' },
    ];
  });

  constructor() {
    if (this.auth.perfil() === 'ESPECIAL') {
      this.activo.set('productos');
    }
  }

  seleccionar(tab: TabPos): void {
    this.activo.set(tab);
  }
}
