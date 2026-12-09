import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { mensajeDeError } from '../../core/api/api-error';
import { Perfil } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { Usuario, UsuariosService } from '../../core/usuarios/usuarios.service';

@Component({
  selector: 'app-usuarios-page',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './usuarios.page.html',
  styleUrl: './usuarios.page.scss',
})
export class UsuariosPage {
  private readonly fb = inject(FormBuilder);
  private readonly usuariosService = inject(UsuariosService);
  private readonly auth = inject(AuthService);

  readonly usuarios = signal<Usuario[]>([]);
  readonly filtro = signal('');
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly error = signal<string | null>(null);
  readonly aviso = signal<string | null>(null);
  readonly formularioVisible = signal(false);
  readonly editando = signal<Usuario | null>(null);

  readonly perfiles: Perfil[] = ['ADMINISTRADOR', 'ESPECIAL', 'VENDEDOR'];

  readonly filtrados = computed(() => {
    const termino = this.filtro().trim().toLowerCase();
    if (!termino) {
      return this.usuarios();
    }
    return this.usuarios().filter(
      (usuario) =>
        usuario.nombre.toLowerCase().includes(termino) ||
        usuario.usuario.toLowerCase().includes(termino) ||
        (usuario.email ?? '').toLowerCase().includes(termino) ||
        usuario.perfil.toLowerCase().includes(termino),
    );
  });

  readonly activos = computed(() => this.usuarios().filter((usuario) => usuario.estado === 1).length);

  readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    usuario: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,30}$/)]],
    email: ['', [Validators.email, Validators.maxLength(150)]],
    password: [''],
    perfil: ['VENDEDOR' as Perfil, [Validators.required]],
  });

  constructor() {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);

    this.usuariosService.listar().subscribe({
      next: (usuarios) => {
        this.usuarios.set(usuarios);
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
    this.formulario.reset({ nombre: '', usuario: '', email: '', password: '', perfil: 'VENDEDOR' });
    this.formulario.controls.usuario.enable();
    this.formulario.controls.email.setValidators([
      Validators.required,
      Validators.email,
      Validators.maxLength(150),
    ]);
    this.formulario.controls.email.updateValueAndValidity();
    this.formulario.controls.password.setValidators([
      Validators.required,
      Validators.minLength(8),
      Validators.maxLength(72),
    ]);
    this.formulario.controls.password.updateValueAndValidity();
    this.error.set(null);
    this.aviso.set(null);
    this.formularioVisible.set(true);
    this.revelarEditor();
  }

  abrirEdicion(usuario: Usuario): void {
    this.editando.set(usuario);
    this.formulario.reset({
      nombre: usuario.nombre,
      usuario: usuario.usuario,
      email: usuario.email ?? '',
      password: '',
      perfil: usuario.perfil,
    });
    this.formulario.controls.usuario.disable();
    this.formulario.controls.email.setValidators([
      Validators.email,
      Validators.maxLength(150),
    ]);
    this.formulario.controls.email.updateValueAndValidity();
    this.formulario.controls.password.setValidators([
      Validators.minLength(8),
      Validators.maxLength(72),
    ]);
    this.formulario.controls.password.updateValueAndValidity();
    this.error.set(null);
    this.aviso.set(null);
    this.formularioVisible.set(true);
    this.revelarEditor();
  }

  cerrarFormulario(): void {
    this.formularioVisible.set(false);
    this.editando.set(null);
  }

  guardar(): void {
    if (this.formulario.invalid || this.guardando()) {
      this.formulario.markAllAsTouched();
      this.enfocarPrimerError();
      return;
    }

    const valores = this.formulario.getRawValue();
    const enEdicion = this.editando();
    this.guardando.set(true);
    this.error.set(null);

    if (enEdicion) {
      this.usuariosService
        .actualizar(enEdicion.id, {
          nombre: valores.nombre.trim(),
          email: valores.email.trim() ? valores.email.trim() : null,
          perfil: valores.perfil,
          password: valores.password.trim() ? valores.password : null,
        })
        .subscribe({
          next: (usuario) => this.finalizar(`Usuario ${usuario.usuario} actualizado.`),
          error: (respuesta) => this.fallar(respuesta),
        });
      return;
    }

    this.usuariosService
      .crear({
        nombre: valores.nombre.trim(),
        usuario: valores.usuario.trim(),
        email: valores.email.trim(),
        password: valores.password,
        perfil: valores.perfil,
      })
      .subscribe({
        next: (usuario) => this.finalizar(`Usuario ${usuario.usuario} creado.`),
        error: (respuesta) => this.fallar(respuesta),
      });
  }

  alternarEstado(usuario: Usuario): void {
    const nuevoEstado = usuario.estado === 1 ? 0 : 1;
    const accion = nuevoEstado === 1 ? 'activar' : 'desactivar';
    if (!confirm(`¿${accion.charAt(0).toUpperCase() + accion.slice(1)} a ${usuario.nombre}?`)) {
      return;
    }

    this.usuariosService.cambiarEstado(usuario.id, nuevoEstado).subscribe({
      next: () => {
        this.aviso.set(`Usuario ${usuario.usuario} ${nuevoEstado === 1 ? 'activado' : 'desactivado'}.`);
        this.cargar();
      },
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  darDeBaja(usuario: Usuario): void {
    if (!confirm(`¿Dar de baja a ${usuario.nombre}? La cuenta quedará inactiva.`)) {
      return;
    }

    this.usuariosService.eliminar(usuario.id).subscribe({
      next: () => {
        this.aviso.set(`Usuario ${usuario.usuario} dado de baja.`);
        this.cargar();
      },
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }

  esMiCuenta(usuario: Usuario): boolean {
    return this.auth.sesion()?.usuario === usuario.usuario;
  }

  private revelarEditor(): void {
    requestAnimationFrame(() => {
      requestAnimationFrame(() => {
        const editor = document.getElementById('titulo-editor')?.closest('section');
        if (!editor) {
          return;
        }
        const reducido = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        editor.scrollIntoView({ behavior: reducido ? 'auto' : 'smooth', block: 'start' });
        document.getElementById('nombre')?.focus({ preventScroll: true });
      });
    });
  }

  private enfocarPrimerError(): void {
    const orden = ['nombre', 'usuario', 'email', 'password', 'perfil'];
    const primero = orden.find((campo) => this.formulario.get(campo)?.invalid);
    if (primero) {
      document.getElementById(primero)?.focus();
    }
  }

  private finalizar(mensaje: string): void {
    this.guardando.set(false);
    this.aviso.set(mensaje);
    this.formularioVisible.set(false);
    this.editando.set(null);
    this.cargar();
  }

  private fallar(respuesta: unknown): void {
    this.guardando.set(false);
    this.error.set(mensajeDeError(respuesta));
  }
}
