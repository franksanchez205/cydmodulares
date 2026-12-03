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
});
