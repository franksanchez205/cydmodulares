import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { ChatRequest, ChatResponse } from '../../core/ai/ai.models';
import { AiService } from '../../core/ai/ai.service';
import { AuthService } from '../../core/auth/auth.service';
import { AgentePage } from './agente.page';

describe('AgentePage', () => {
  const solicitudes: ChatRequest[] = [];
  const respuesta: ChatResponse = {
    id: 1,
    answer: 'a'.repeat(3200),
    citations: [],
    provider: 'local-rag',
    grounded: true,
  };

  beforeEach(async () => {
    solicitudes.length = 0;
    await TestBed.configureTestingModule({
      imports: [AgentePage],
      providers: [
        {
          provide: AiService,
          useValue: {
            chat: (request: ChatRequest) => {
              solicitudes.push(request);
              return of(respuesta);
            },
            resumenEjecutivo: () => of(null),
          },
        },
        { provide: AuthService, useValue: { esAdministrador: signal(false) } },
      ],
    }).compileComponents();
  });

  it('recorta la respuesta anterior para no exceder el límite del backend', () => {
    const fixture = TestBed.createComponent(AgentePage);
    const page = fixture.componentInstance;

    page.borrador.set('¿cuántas ventas hay?');
    page.enviar();
    page.borrador.set('¿y cuántas unidades se vendieron?');
    page.enviar();

    expect(solicitudes.length).toBe(2);
    const historial = solicitudes[1].historial;
    expect(historial.length).toBe(2);
    expect(historial[1].content.length).toBe(2000);
    expect(historial[1].content.endsWith('…')).toBeTrue();
  });
});
