import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { EmailLog, EmailRequest, EmailResponse } from './email.models';

@Injectable({ providedIn: 'root' })
export class EmailService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/emails`;

  enviar(request: EmailRequest): Observable<EmailResponse> {
    return this.http.post<EmailResponse>(this.baseUrl, request);
  }

  historial(): Observable<EmailLog[]> {
    return this.http.get<EmailLog[]>(`${this.baseUrl}/logs`);
  }

  salud(): Observable<{ status: string }> {
    return this.http.get<{ status: string }>(`${this.baseUrl}/health`);
  }
}
