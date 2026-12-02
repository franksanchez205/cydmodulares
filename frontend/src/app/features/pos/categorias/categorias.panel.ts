import { Component, computed, inject, signal } from '@angular/core';
import { SlicePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { mensajeDeError } from '../../../core/api/api-error';
import { Perfil } from '../../../core/auth/auth.models';
import { AuthService } from '../../../core/auth/auth.service';
import { Categoria, CategoriasService } from '../../../core/pos/pos.service';

@Component({
  selector: 'app-categorias-panel',
  imports: [ReactiveFormsModule, SlicePipe],
  templateUrl: './categorias.panel.html',
  styleUrls: ['../pos-panel.scss', './categorias.panel.scss'],
})
export class CategoriasPanel {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(CategoriasService);
  private readonly auth = inject(AuthService);

  readonly categorias = signal<Categoria[]>([]);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly error = signal<string | null>(null);
  readonly aviso = signal<string | null>(null);
  readonly filtro = signal('');
  readonly formVisible = signal(false);
  readonly editando = signal<Categoria | null>(null);

  readonly puedeEscribir = computed(() => {
    const perfil = this.auth.perfil();
    return perfil === 'ADMINISTRADOR' || perfil === 'ESPECIAL';
  });

  readonly puedeEliminar = computed(() => this.auth.perfil() === 'ADMINISTRADOR');

  readonly filtradas = computed(() => {
    const termino = this.filtro().trim().toLowerCase();
    if (!termino) {
      return this.categorias();
    }
    return this.categorias().filter((categoria) => categoria.nombre.toLowerCase().includes(termino));
  });

  readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(100)]],
  });

  constructor() {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.service.listar().subscribe({
      next: (categorias) => {
        this.categorias.set(categorias);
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
    this.formulario.reset({ nombre: '' });
    this.error.set(null);
    this.aviso.set(null);
    this.formVisible.set(true);
  }

  abrirEdicion(categoria: Categoria): void {
    this.editando.set(categoria);
    this.formulario.reset({ nombre: categoria.nombre });
    this.error.set(null);
    this.aviso.set(null);
    this.formVisible.set(true);
  }

  cerrar(): void {
    this.formVisible.set(false);
    this.editando.set(null);
  }

  guardar(): void {
    if (this.formulario.invalid || this.guardando()) {
      this.formulario.markAllAsTouched();
      return;
    }

    const nombre = this.formulario.getRawValue().nombre.trim();
    const enEdicion = this.editando();
    this.guardando.set(true);
    this.error.set(null);

    const peticion = enEdicion
      ? this.service.actualizar(enEdicion.id, nombre)
      : this.service.crear(nombre);

    peticion.subscribe({
      next: (categoria) => {
        this.guardando.set(false);
        this.formVisible.set(false);
        this.editando.set(null);
        this.aviso.set(`Categoría ${categoria.nombre} guardada.`);
        this.cargar();
      },
      error: (respuesta) => {
        this.guardando.set(false);
        this.error.set(mensajeDeError(respuesta));
      },
    });
  }

  eliminar(categoria: Categoria): void {
    if (!confirm(`¿Eliminar la categoría ${categoria.nombre}?`)) {
      return;
    }
    this.service.eliminar(categoria.id).subscribe({
      next: () => {
        this.aviso.set(`Categoría ${categoria.nombre} eliminada.`);
        this.cargar();
      },
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  perfilActual(): Perfil | null {
    return this.auth.perfil();
  }
}
