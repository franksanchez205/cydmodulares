import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { mensajeDeError } from '../../../core/api/api-error';
import { AuthService } from '../../../core/auth/auth.service';
import {
  Cliente,
  ClientesService,
  Producto,
  ProductosService,
  Venta,
  VentasService,
} from '../../../core/pos/pos.service';

interface LineaCarrito {
  producto: Producto;
  cantidad: number;
}

const IMPUESTO_PREVIEW = 0.19;

@Component({
  selector: 'app-ventas-panel',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './ventas.panel.html',
  styleUrls: ['../pos-panel.scss', './ventas.panel.scss'],
})
export class VentasPanel {
  private readonly fb = inject(FormBuilder);
  private readonly ventasService = inject(VentasService);
  private readonly clientesService = inject(ClientesService);
  private readonly productosService = inject(ProductosService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private origenFoco: HTMLElement | null = null;

  readonly ventas = signal<Venta[]>([]);
  readonly clientes = signal<Cliente[]>([]);
  readonly productos = signal<Producto[]>([]);
  readonly carrito = signal<LineaCarrito[]>([]);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly error = signal<string | null>(null);
  readonly aviso = signal<string | null>(null);
  readonly seleccionProducto = signal(0);
  readonly cantidad = signal(1);
  readonly filtroFechaInicial = signal('');
  readonly filtroFechaFinal = signal('');
  readonly esAdministrador = computed(() => this.auth.perfil() === 'ADMINISTRADOR');

  readonly productosDisponibles = computed(() => this.productos().filter((p) => p.stock > 0));

  readonly neto = computed(() =>
    this.carrito().reduce(
      (total: number, linea: LineaCarrito) => total + linea.producto.precioVenta * linea.cantidad,
      0,
    ),
  );
  readonly impuesto = computed(() => this.neto() * IMPUESTO_PREVIEW);
  readonly total = computed(() => this.neto() + this.impuesto());

  readonly impuestoPorcentaje = IMPUESTO_PREVIEW * 100;

  readonly formulario = this.fb.nonNullable.group({
    clienteId: [0, [Validators.required, Validators.min(1)]],
    metodoPago: ['Efectivo', [Validators.required, Validators.maxLength(40)]],
  });

  readonly ventaCorreo = signal<Venta | null>(null);
  readonly enviandoFactura = signal(false);
  readonly formCorreoFactura = this.fb.nonNullable.group({
    to: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    toName: ['', [Validators.required, Validators.maxLength(150)]],
    message: ['', [Validators.maxLength(2000)]],
  });

  constructor() {
    this.cargarCatalogos();
    this.cargarVentas();
    this.destroyRef.onDestroy(() => {
      document.body.style.overflow = '';
      document.body.style.paddingRight = '';
    });
  }

  cargarCatalogos(): void {
    this.clientesService.listar().subscribe({
      next: (clientes) => this.clientes.set(clientes),
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
    this.productosService.listar().subscribe({
      next: (productos) => this.productos.set(productos),
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  cargarVentas(): void {
    this.cargando.set(true);
    this.ventasService.listar(this.filtroFechaInicial() || undefined, this.filtroFechaFinal() || undefined).subscribe({
      next: (ventas) => {
        this.ventas.set(ventas);
        this.cargando.set(false);
      },
      error: (respuesta) => {
        this.error.set(mensajeDeError(respuesta));
        this.cargando.set(false);
      },
    });
  }

  agregar(): void {
    const productoId = Number(this.seleccionProducto());
    const producto = this.productos().find((p) => p.id === productoId);
    const cantidad = Math.max(1, Math.floor(Number(this.cantidad())));

    if (!producto) {
      this.error.set('Selecciona un producto para agregar.');
      return;
    }

    const existente = this.carrito().find((linea) => linea.producto.id === producto.id);
    const enCarrito = existente?.cantidad ?? 0;
    if (enCarrito + cantidad > producto.stock) {
      this.error.set(`Stock insuficiente de ${producto.descripcion} (disponible: ${producto.stock}).`);
      return;
    }

    this.error.set(null);
    if (existente) {
      this.carrito.update((lineas) =>
        lineas.map((linea) =>
          linea.producto.id === producto.id ? { ...linea, cantidad: linea.cantidad + cantidad } : linea,
        ),
      );
    } else {
      this.carrito.update((lineas) => [...lineas, { producto, cantidad }]);
    }
    this.cantidad.set(1);
    this.seleccionProducto.set(0);
  }

  quitar(productoId: number): void {
    this.carrito.update((lineas) => lineas.filter((linea) => linea.producto.id !== productoId));
  }

  cambiarCantidad(productoId: number, valor: string): void {
    const cantidad = Math.max(1, Math.floor(Number(valor) || 1));
    this.carrito.update((lineas) =>
      lineas.map((linea) => {
        if (linea.producto.id !== productoId) {
          return linea;
        }
        return { ...linea, cantidad: Math.min(cantidad, linea.producto.stock) };
      }),
    );
  }

  confirmar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    if (this.carrito().length === 0) {
      this.error.set('Agrega al menos un producto a la venta.');
      return;
    }

    const valores = this.formulario.getRawValue();
    const request = {
      clienteId: Number(valores.clienteId),
      metodoPago: valores.metodoPago.trim(),
      items: this.carrito().map((linea) => ({
        productoId: linea.producto.id,
        cantidad: linea.cantidad,
      })),
    };

    this.guardando.set(true);
    this.error.set(null);
    this.ventasService.crear(request).subscribe({
      next: (venta) => {
        this.guardando.set(false);
        this.carrito.set([]);
        this.formulario.controls.clienteId.setValue(0);
        this.aviso.set(`Venta #${venta.codigo} registrada por ${this.formatear(venta.total)}.`);
        this.cargarVentas();
        this.cargarCatalogos();
      },
      error: (respuesta) => {
        this.guardando.set(false);
        this.error.set(mensajeDeError(respuesta));
      },
    });
  }

  descargarFactura(venta: Venta): void {
    this.ventasService.factura(venta.id).subscribe({
      next: (archivo) => {
        const url = URL.createObjectURL(archivo);
        const enlace = document.createElement('a');
        enlace.href = url;
        enlace.download = `factura-${venta.codigo}.pdf`;
        enlace.click();
        URL.revokeObjectURL(url);
      },
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  abrirCorreoFactura(venta: Venta): void {
    this.error.set(null);
    this.aviso.set(null);
    this.origenFoco = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    this.ventaCorreo.set(venta);
    const cliente = this.clientes().find((c) => c.id === venta.clienteId);
    this.formCorreoFactura.reset({
      to: cliente?.email ?? '',
      toName: cliente?.nombre ?? venta.cliente,
      message: '',
    });
    const anchoBarra = window.innerWidth - document.documentElement.clientWidth;
    document.body.style.paddingRight = anchoBarra > 0 ? `${anchoBarra}px` : '';
    document.body.style.overflow = 'hidden';
    setTimeout(() => document.getElementById('factura-email')?.focus());
  }

  cerrarCorreoFactura(): void {
    this.ventaCorreo.set(null);
    this.liberarModal();
  }

  private liberarModal(): void {
    document.body.style.overflow = '';
    document.body.style.paddingRight = '';
    this.origenFoco?.focus({ preventScroll: true });
    this.origenFoco = null;
  }

  enviarFactura(): void {
    const venta = this.ventaCorreo();
    if (!venta) {
      return;
    }
    if (this.formCorreoFactura.invalid) {
      this.formCorreoFactura.markAllAsTouched();
      return;
    }

    const valores = this.formCorreoFactura.getRawValue();
    this.enviandoFactura.set(true);
    this.ventasService
      .enviarFacturaPorCorreo(venta.id, {
        to: valores.to.trim(),
        toName: valores.toName.trim(),
        message: valores.message.trim() || undefined,
      })
      .subscribe({
        next: (respuesta) => {
          this.enviandoFactura.set(false);
          this.ventaCorreo.set(null);
          this.liberarModal();
          this.aviso.set(respuesta.message || `Factura #${venta.codigo} enviada.`);
        },
        error: (respuesta) => {
          this.enviandoFactura.set(false);
          this.error.set(mensajeDeError(respuesta));
        },
      });
  }

  anular(venta: Venta): void {    if (!confirm(`¿Anular la venta #${venta.codigo}? Se revertirá el stock y las compras del cliente.`)) {
      return;
    }
    this.ventasService.anular(venta.id).subscribe({
      next: () => {
        this.aviso.set(`Venta #${venta.codigo} anulada.`);
        this.cargarVentas();
        this.cargarCatalogos();
      },
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  formatear(valor: number): string {
    return new Intl.NumberFormat('es-CO', {
      style: 'currency',
      currency: 'COP',
      maximumFractionDigits: 0,
    }).format(valor);
  }

  unidades(venta: Venta): number {
    return venta.detalles.reduce((total: number, detalle) => total + detalle.cantidad, 0);
  }
}
