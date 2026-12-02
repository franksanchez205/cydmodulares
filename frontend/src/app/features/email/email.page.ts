import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { mensajeDeError } from '../../core/api/api-error';
import { EmailLog } from '../../core/email/email.models';
import { EmailService } from '../../core/email/email.service';

@Component({
  selector: 'app-email-page',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './email.page.html',
  styleUrl: './email.page.scss',
})
export class EmailPage {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(EmailService);

  readonly historial = signal<EmailLog[]>([]);
  readonly enviando = signal(false);
  readonly cargandoHistorial = signal(true);
  readonly error = signal<string | null>(null);
  readonly aviso = signal<string | null>(null);
  readonly filtro = signal('');
  readonly estadoServicio = signal<'cargando' | 'ok' | 'error'>('cargando');

  readonly filtrado = computed(() => {
    const termino = this.filtro().trim().toLowerCase();
    if (!termino) {
      return this.historial();
    }
    return this.historial().filter(
      (log) =>
        log.to.toLowerCase().includes(termino) ||
        log.subject.toLowerCase().includes(termino) ||
        log.status.toLowerCase().includes(termino) ||
        log.createdBy.toLowerCase().includes(termino),
    );
  });

  readonly formulario = this.fb.nonNullable.group({
    to: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    toName: ['', [Validators.required, Validators.maxLength(150)]],
    subject: ['', [Validators.required, Validators.maxLength(200)]],
    message: ['', [Validators.required, Validators.maxLength(50000)]],
  });

  constructor() {
    this.cargarHistorial();
    this.service.salud().subscribe({
      next: () => this.estadoServicio.set('ok'),
      error: () => this.estadoServicio.set('error'),
    });
  }

  cargarHistorial(): void {
    this.cargandoHistorial.set(true);
    this.service.historial().subscribe({
      next: (historial) => {
        this.historial.set(historial);
        this.cargandoHistorial.set(false);
      },
      error: (respuesta) => {
        this.cargandoHistorial.set(false);
        this.error.set(mensajeDeError(respuesta));
      },
    });
  }

  enviar(): void {
    if (this.formulario.invalid || this.enviando()) {
      this.formulario.markAllAsTouched();
      return;
    }

    const valores = this.formulario.getRawValue();
    this.enviando.set(true);
    this.error.set(null);
    this.aviso.set(null);

    this.service
      .enviar({
        to: valores.to.trim(),
        toName: valores.toName.trim(),
        subject: valores.subject.trim(),
        message: valores.message,
      })
      .subscribe({
        next: (respuesta) => {
          this.enviando.set(false);
          this.formulario.reset({ to: '', toName: '', subject: '', message: '' });
          this.aviso.set(respuesta.message || 'Correo enviado correctamente.');
          this.cargarHistorial();
        },
        error: (respuesta) => {
          this.enviando.set(false);
          this.error.set(mensajeDeError(respuesta));
          this.cargarHistorial();
        },
      });
  }

  estadoEtiqueta(): string {
    switch (this.estadoServicio()) {
      case 'ok':
        return 'Servicio operativo';
      case 'error':
        return 'Servicio no disponible';
      default:
        return 'Verificando servicio';
    }
  }
}
