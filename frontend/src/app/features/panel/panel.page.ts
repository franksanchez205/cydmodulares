import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';

interface AccesoRapido {
  numero: string;
  titulo: string;
  descripcion: string;
  ruta: string;
  disponible: boolean;
}

@Component({
  selector: 'app-panel-page',
  imports: [RouterLink],
  templateUrl: './panel.page.html',
  styleUrl: './panel.page.scss',
})
export class PanelPage {
  private readonly auth = inject(AuthService);

  readonly nombre = this.auth.nombre;
  readonly usuario = computed(() => this.auth.sesion()?.usuario ?? '');
  readonly perfil = computed(() => {
    switch (this.auth.perfil()) {
      case 'ADMINISTRADOR':
        return 'Administrador';
      case 'ESPECIAL':
        return 'Especialista';
      default:
        return 'Vendedor';
    }
  });

  readonly fecha = new Intl.DateTimeFormat('es-CO', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  }).format(new Date());

  readonly accesos: AccesoRapido[] = [
    {
      numero: '01',
      titulo: 'Punto de venta',
      descripcion: 'Categorías, productos, clientes y ventas con factura.',
      ruta: '/pos',
      disponible: true,
    },
    {
      numero: '02',
      titulo: 'Panel de correos',
      descripcion: 'Envío de correos con historial y estado de entrega.',
      ruta: '/correos',
      disponible: true,
    },
    {
      numero: '03',
      titulo: 'Agente del proyecto',
      descripcion: 'Consultas sobre la operación y la documentación del sistema.',
      ruta: '/agente',
      disponible: false,
    },
    {
      numero: '04',
      titulo: 'Usuarios y permisos',
      descripcion: 'Altas, edición, activación y baja lógica de cuentas.',
      ruta: '/usuarios',
      disponible: true,
    },
  ];

  readonly accesosVisibles = computed(() =>
    this.accesos.filter((acceso) => {
      if (acceso.ruta === '/usuarios') {
        return this.auth.esAdministrador();
      }
      if (acceso.ruta === '/correos') {
        const perfil = this.auth.perfil();
        return perfil === 'ADMINISTRADOR' || perfil === 'ESPECIAL';
      }
      return true;
    }),
  );
}
