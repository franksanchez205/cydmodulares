import { Component, computed, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { mensajeDeError } from '../../../core/api/api-error';
import { AuthService } from '../../../core/auth/auth.service';
import { Categoria, CategoriasService, Producto, ProductosService } from '../../../core/pos/pos.service';

@Component({
  selector: 'app-productos-panel',
  imports: [ReactiveFormsModule, CurrencyPipe],
  templateUrl: './productos.panel.html',
  styleUrls: ['../pos-panel.scss', './productos.panel.scss'],
})
export class ProductosPanel {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(ProductosService);
  private readonly categoriasService = inject(CategoriasService);
  private readonly auth = inject(AuthService);

  readonly productos = signal<Producto[]>([]);
  readonly categorias = signal<Categoria[]>([]);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly error = signal<string | null>(null);
  readonly aviso = signal<string | null>(null);
  readonly filtro = signal('');
  readonly modoPrecio = signal<'margen' | 'manual'>('margen');
  readonly formVisible = signal(false);
  readonly editando = signal<Producto | null>(null);

  readonly puedeEscribir = computed(() => {
    const perfil = this.auth.perfil();
    return perfil === 'ADMINISTRADOR' || perfil === 'ESPECIAL';
  });

  readonly filtrados = computed(() => {
    const termino = this.filtro().trim().toLowerCase();
    if (!termino) {
      return this.productos();
    }
    return this.productos().filter(
      (producto) =>
        producto.codigo.toLowerCase().includes(termino) ||
        producto.descripcion.toLowerCase().includes(termino) ||
        producto.categoria.toLowerCase().includes(termino),
    );
  });

  readonly formulario = this.fb.nonNullable.group({
    categoriaId: [0, [Validators.required, Validators.min(1)]],
    codigo: [''],
    descripcion: ['', [Validators.required, Validators.maxLength(255)]],
    imagen: [''],
    stock: [0, [Validators.required, Validators.min(0)]],
    precioCompra: [0, [Validators.required, Validators.min(0)]],
    precioVenta: [0, [Validators.min(0)]],
    porcentajeMargen: [40, [Validators.min(0), Validators.max(1000)]],
  });

  constructor() {
    this.cargar();
    this.categoriasService.listar().subscribe({
      next: (categorias) => this.categorias.set(categorias),
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  cargar(): void {
    this.cargando.set(true);
    this.service.listar().subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargando.set(false);
      },
      error: (respuesta) => {
        this.error.set(mensajeDeError(respuesta));
        this.cargando.set(false);
      },
    });
  }

  abrirCreacion(): void {
    this.editando.set(null);
    this.formulario.reset({
      categoriaId: this.categorias()[0]?.id ?? 0,
      codigo: '',
      descripcion: '',
      imagen: '',
      stock: 0,
      precioCompra: 0,
      precioVenta: 0,
      porcentajeMargen: 40,
    });
    this.cambiarModoPrecio('margen');
    this.error.set(null);
    this.aviso.set(null);
    this.formVisible.set(true);
  }

  abrirEdicion(producto: Producto): void {
    this.editando.set(producto);
    this.formulario.reset({
      categoriaId: producto.categoriaId,
      codigo: producto.codigo,
      descripcion: producto.descripcion,
      imagen: producto.imagen ?? '',
      stock: producto.stock,
      precioCompra: producto.precioCompra,
      precioVenta: producto.precioVenta,
      porcentajeMargen: producto.margen,
    });
    this.cambiarModoPrecio('manual');
    this.error.set(null);
    this.aviso.set(null);
    this.formVisible.set(true);
  }

  cambiarModoPrecio(modo: 'margen' | 'manual'): void {
    this.modoPrecio.set(modo);
    const venta = this.formulario.controls.precioVenta;
    const margen = this.formulario.controls.porcentajeMargen;
    if (modo === 'margen') {
      margen.enable();
      venta.disable();
    } else {
      venta.enable();
      margen.disable();
    }
  }

  cerrar(): void {
    this.formVisible.set(false);
    this.editando.set(null);
  }

  guardar(): void {
    if (this.formulario.invalid || this.guardando()) {
      this.formulario.markAllAsTouched();
      this.enfocarPrimerError();
      return;
    }

    const valores = this.formulario.getRawValue();
    const porMargen = this.modoPrecio() === 'margen';
    const request: Record<string, unknown> = {
      categoriaId: Number(valores.categoriaId),
      codigo: valores.codigo.trim() || null,
      descripcion: valores.descripcion.trim(),
      imagen: valores.imagen.trim() || null,
      stock: Number(valores.stock),
      precioCompra: Number(valores.precioCompra),
      precioVenta: porMargen ? null : Number(valores.precioVenta),
      porcentajeMargen: porMargen ? Number(valores.porcentajeMargen) : null,
    };

    const enEdicion = this.editando();
    this.guardando.set(true);
    this.error.set(null);

    const peticion = enEdicion
      ? this.service.actualizar(enEdicion.id, request)
      : this.service.crear(request);

    peticion.subscribe({
      next: (producto) => {
        this.guardando.set(false);
        this.formVisible.set(false);
        this.editando.set(null);
        this.aviso.set(`Producto ${producto.codigo} guardado.`);
        this.cargar();
      },
      error: (respuesta) => {
        this.guardando.set(false);
        this.error.set(mensajeDeError(respuesta));
      },
    });
  }

  eliminar(producto: Producto): void {
    if (!confirm(`¿Eliminar el producto ${producto.descripcion}?`)) {
      return;
    }
    this.service.eliminar(producto.id).subscribe({
      next: () => {
        this.aviso.set(`Producto ${producto.codigo} eliminado.`);
        this.cargar();
      },
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  private enfocarPrimerError(): void {
    const ids: Record<string, string> = {
      categoriaId: 'producto-categoria',
      descripcion: 'producto-descripcion',
      codigo: 'producto-codigo',
      stock: 'producto-stock',
      precioCompra: 'producto-compra',
      precioVenta: 'producto-venta',
      porcentajeMargen: 'producto-margen',
      imagen: 'producto-imagen',
    };
    const primero = Object.keys(ids).find((campo) => this.formulario.get(campo)?.invalid);
    if (primero) {
      document.getElementById(ids[primero])?.focus();
    }
  }
}
