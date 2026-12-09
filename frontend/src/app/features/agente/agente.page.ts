import { Component, inject, signal } from '@angular/core';

import { mensajeDeError } from '../../core/api/api-error';
import { ChatResponse, MensajeHistorial, ResumenEjecutivoResponse } from '../../core/ai/ai.models';
import { AiService } from '../../core/ai/ai.service';
import { AuthService } from '../../core/auth/auth.service';

interface MensajeVista {
  role: 'user' | 'assistant';
  contenido: string;
  citas: ChatResponse['citations'];
  proveedor?: string;
}

const HISTORIAL_MAX_CARACTERES = 2000;

const BIENVENIDA: MensajeVista = {
  role: 'assistant',
  contenido:
    'Hola. Soy el agente de CYD Modulares. Puedo ayudarte con el POS, inventario, ventas, factura, correos, permisos y arquitectura del proyecto. Si lo indicas, también puedo consultar la web sobre un tema y citar las fuentes. ¿Qué necesitas?',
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
  private readonly auth = inject(AuthService);

  readonly esAdministrador = this.auth.esAdministrador;
  readonly mensajes = signal<MensajeVista[]>([BIENVENIDA]);
  readonly borrador = signal('');
  readonly procesando = signal(false);
  readonly error = signal<string | null>(null);
  readonly buscarWeb = signal(false);
  readonly resumenDesde = signal(this.fechaLocal(this.inicioDeMes()));
  readonly resumenHasta = signal(this.fechaLocal(new Date()));
  readonly generandoResumen = signal(false);
  readonly resumenError = signal<string | null>(null);
  readonly resumen = signal<ResumenEjecutivoResponse | null>(null);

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

    this.service.chat({ message: texto, historial: historialActual, buscarWeb: this.buscarWeb() }).subscribe({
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
          { role: 'user' as const, content: texto },
          { role: 'assistant' as const, content: this.recortarParaHistorial(respuesta.answer) },
        ].slice(-10));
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

  alCambiarWeb(evento: Event): void {
    this.buscarWeb.set((evento.target as HTMLInputElement).checked);
  }

  alCambiarDesde(evento: Event): void {
    this.resumenDesde.set((evento.target as HTMLInputElement).value);
  }

  alCambiarHasta(evento: Event): void {
    this.resumenHasta.set((evento.target as HTMLInputElement).value);
  }

  generarResumen(evento?: Event): void {
    evento?.preventDefault();
    if (this.generandoResumen()) {
      return;
    }
    const desde = this.resumenDesde();
    const hasta = this.resumenHasta();
    if (!desde || !hasta) {
      this.resumenError.set('Selecciona el período del resumen.');
      return;
    }
    if (desde > hasta) {
      this.resumenError.set('La fecha inicial no puede ser posterior a la final.');
      return;
    }

    this.generandoResumen.set(true);
    this.resumenError.set(null);
    this.service.resumenEjecutivo({ desde, hasta }).subscribe({
      next: (informe) => {
        this.resumen.set(informe);
        this.generandoResumen.set(false);
      },
      error: (respuesta) => {
        this.generandoResumen.set(false);
        this.resumenError.set(mensajeDeError(respuesta));
      },
    });
  }

  alEnviar(evento: Event): void {
    evento.preventDefault();
    this.enviar();
  }

  private recortarParaHistorial(texto: string): string {
    return texto.length > HISTORIAL_MAX_CARACTERES
      ? `${texto.slice(0, HISTORIAL_MAX_CARACTERES - 1)}…`
      : texto;
  }

  private inicioDeMes(): Date {
    const hoy = new Date();
    return new Date(hoy.getFullYear(), hoy.getMonth(), 1);
  }

  private fechaLocal(fecha: Date): string {
    const anio = fecha.getFullYear();
    const mes = String(fecha.getMonth() + 1).padStart(2, '0');
    const dia = String(fecha.getDate()).padStart(2, '0');
    return `${anio}-${mes}-${dia}`;
  }
}
