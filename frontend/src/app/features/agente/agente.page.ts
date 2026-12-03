import { Component, inject, signal } from '@angular/core';

import { mensajeDeError } from '../../core/api/api-error';
import { ChatResponse, MensajeHistorial } from '../../core/ai/ai.models';
import { AiService } from '../../core/ai/ai.service';

interface MensajeVista {
  role: 'user' | 'assistant';
  contenido: string;
  citas: ChatResponse['citations'];
  proveedor?: string;
}

const BIENVENIDA: MensajeVista = {
  role: 'assistant',
  contenido:
    'Hola. Soy el agente de CYD Modulares. Puedo ayudarte con el POS, inventario, ventas, factura, correos, permisos y arquitectura del proyecto. ¿Qué necesitas?',
  citas: [],
};

@Component({
  selector: 'app-agente-page',
  imports: [],
  templateUrl: './agente.page.html',
  styleUrl: './agente.page.scss',
})
export class AgentePage {
  private readonly service = inject(AiService);

  readonly mensajes = signal<MensajeVista[]>([BIENVENIDA]);
  readonly borrador = signal('');
  readonly procesando = signal(false);
  readonly error = signal<string | null>(null);

  private readonly historial = signal<MensajeHistorial[]>([]);

  enviar(): void {
    const texto = this.borrador().trim();
    if (!texto || this.procesando()) {
      return;
    }

    const historialActual = this.historial();
    this.mensajes.update((mensajes) => [
      ...mensajes,
      { role: 'user', contenido: texto, citas: [] },
    ]);
    this.borrador.set('');
    this.procesando.set(true);
    this.error.set(null);

    this.service.chat({ message: texto, historial: historialActual }).subscribe({
      next: (respuesta) => {
        this.mensajes.update((mensajes) => [
          ...mensajes,
          {
            role: 'assistant',
            contenido: respuesta.answer,
            citas: respuesta.citations ?? [],
            proveedor: respuesta.provider,
          },
        ]);
        this.historial.update((historial) => [
          ...historial,
          { role: 'user', content: texto },
          { role: 'assistant', content: respuesta.answer },
        ]);
        this.procesando.set(false);
      },
      error: (respuesta) => {
        this.procesando.set(false);
        this.error.set(mensajeDeError(respuesta));
      },
    });
  }

  limpiar(): void {
    this.mensajes.set([BIENVENIDA]);
    this.historial.set([]);
    this.error.set(null);
  }

  alEscribir(evento: Event): void {
    this.borrador.set((evento.target as HTMLTextAreaElement).value);
  }

  alEnviar(evento: Event): void {
    evento.preventDefault();
    this.enviar();
  }
}
