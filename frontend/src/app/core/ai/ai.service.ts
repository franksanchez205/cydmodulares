import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { ChatRequest, ChatResponse, ResumenEjecutivoRequest, ResumenEjecutivoResponse } from './ai.models';

@Injectable({ providedIn: 'root' })
export class AiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/agente`;

  chat(request: ChatRequest): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(`${this.baseUrl}/chat`, request);
  }

  resumenEjecutivo(request: ResumenEjecutivoRequest): Observable<ResumenEjecutivoResponse> {
    return this.http.post<ResumenEjecutivoResponse>(`${this.baseUrl}/resumen-ejecutivo`, request);
  }
}
