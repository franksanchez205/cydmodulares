import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { AiService } from './ai.service';

describe('AiService', () => {
  let service: AiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('envía la pregunta con historial al agente', () => {
    service
      .chat({
        message: '¿Cómo se calcula el impuesto?',
        historial: [{ role: 'user', content: 'Hola' }],
      })
      .subscribe((respuesta) => {
        expect(respuesta.answer).toContain('impuesto');
        expect(respuesta.citations.length).toBe(1);
      });

    const peticion = http.expectOne(`${environment.apiBaseUrl}/agente/chat`);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body.message).toBe('¿Cómo se calcula el impuesto?');
    peticion.flush({
      id: 1,
      answer: 'El impuesto se calcula con la tasa configurada.',
      citations: [{ source: 'SPEC-pos-core.md', section: 'Ventas', snippet: 'Neto más impuesto.' }],
      provider: 'local-rag',
      grounded: true,
    });
  });

  it('solicita el resumen ejecutivo con el período indicado', () => {
    service
      .resumenEjecutivo({ desde: '2026-11-01', hasta: '2026-11-30' })
      .subscribe((respuesta) => {
        expect(respuesta.periodo).toBe('2026-11-01 a 2026-11-30');
        expect(respuesta.proveedor).toBe('openai');
      });

    const peticion = http.expectOne(`${environment.apiBaseUrl}/agente/resumen-ejecutivo`);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ desde: '2026-11-01', hasta: '2026-11-30' });
    peticion.flush({
      periodo: '2026-11-01 a 2026-11-30',
      resumen: 'Informe de solo lectura.',
      consolidado: 'KPIs consolidados.',
      analisis: 'Análisis financiero.',
      proveedor: 'openai',
    });
  });
});
