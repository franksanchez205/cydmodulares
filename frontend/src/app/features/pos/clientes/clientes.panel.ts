import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { mensajeDeError } from '../../../core/api/api-error';
import { AuthService } from '../../../core/auth/auth.service';
import { Cliente, ClientesService } from '../../../core/pos/pos.service';

@Component({
  selector: 'app-clientes-panel',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './clientes.panel.html',
  styleUrls: ['../pos-panel.scss', './clientes.panel.scss'],
})
export class ClientesPanel {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(ClientesService);
  private readonly auth = inject(AuthService);

  readonly clientes = signal<Cliente[]>([]);
  readonly cargando = signal(false);
  readonly guardando = signal(false);
  readonly error = signal<string | null>(null);
  readonly aviso = signal<string | null>(null);
  readonly filtro = signal('');
  readonly formVisible = signal(false);
  readonly editando = signal<Cliente | null>(null);

  readonly puedeEscribir = computed(() => {
    const perfil = this.auth.perfil();
    return perfil === 'ADMINISTRADOR' || perfil === 'VENDEDOR';
  });

  readonly puedeEliminar = computed(() => this.auth.perfil() === 'ADMINISTRADOR');

  readonly filtrados = computed(() => {
    const termino = this.filtro().trim().toLowerCase();
    if (!termino) {
      return this.clientes();
    }
    return this.clientes().filter(
      (cliente) =>
        cliente.nombre.toLowerCase().includes(termino) ||
        cliente.documento.toLowerCase().includes(termino) ||
        cliente.email.toLowerCase().includes(termino),
    );
  });

  readonly formulario = this.fb.nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    documento: ['', [Validators.required, Validators.maxLength(40)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    telefono: ['', [Validators.required, Validators.maxLength(30)]],
    direccion: ['', [Validators.required, Validators.maxLength(255)]],
    fechaNacimiento: ['', [Validators.required]],
  });

  constructor() {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.service.listar().subscribe({
      next: (clientes) => {
        this.clientes.set(clientes);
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
      nombre: '',
      documento: '',
      email: '',
      telefono: '',
      direccion: '',
      fechaNacimiento: '',
    });
    this.error.set(null);
    this.aviso.set(null);
    this.formVisible.set(true);
  }

  abrirEdicion(cliente: Cliente): void {
    this.editando.set(cliente);
    this.formulario.reset({
      nombre: cliente.nombre,
      documento: cliente.documento,
      email: cliente.email,
      telefono: cliente.telefono,
      direccion: cliente.direccion,
      fechaNacimiento: cliente.fechaNacimiento,
    });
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

    const valores = this.formulario.getRawValue();
    const request: Record<string, unknown> = {
      nombre: valores.nombre.trim(),
      documento: valores.documento.trim(),
      email: valores.email.trim(),
      telefono: valores.telefono.trim(),
      direccion: valores.direccion.trim(),
      fechaNacimiento: valores.fechaNacimiento,
    };

    const enEdicion = this.editando();
    this.guardando.set(true);
    this.error.set(null);

    const peticion = enEdicion
      ? this.service.actualizar(enEdicion.id, request)
      : this.service.crear(request);

    peticion.subscribe({
      next: (cliente) => {
        this.guardando.set(false);
        this.formVisible.set(false);
        this.editando.set(null);
        this.aviso.set(`Cliente ${cliente.nombre} guardado.`);
        this.cargar();
      },
      error: (respuesta) => {
        this.guardando.set(false);
        this.error.set(mensajeDeError(respuesta));
      },
    });
  }

  eliminar(cliente: Cliente): void {
    if (!confirm(`¿Eliminar al cliente ${cliente.nombre}?`)) {
      return;
    }
    this.service.eliminar(cliente.id).subscribe({
      next: () => {
        this.aviso.set(`Cliente ${cliente.nombre} eliminado.`);
        this.cargar();
      },
      error: (respuesta) => this.error.set(mensajeDeError(respuesta)),
    });
  }
}
