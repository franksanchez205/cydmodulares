import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { EmailService } from './email.service';

describe('EmailService', () => {
  let service: EmailService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(EmailService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('envía el contrato del correo al backend', () => {
    service
      .enviar({
        to: 'cliente@example.com',
        toName: 'Cliente',
        subject: 'Cotización',
        message: '<p>Hola</p>',
      })
      .subscribe((respuesta) => expect(respuesta.success).toBeTrue());

    const peticion = http.expectOne(`${environment.apiBaseUrl}/emails`);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body.subject).toBe('Cotización');
    peticion.flush({ success: true, message: 'Correo enviado correctamente' });
  });

  it('consulta el historial y el estado del servicio', () => {
    service.historial().subscribe((logs) => expect(logs.length).toBe(1));
    http.expectOne(`${environment.apiBaseUrl}/emails/logs`).flush([
      {
        id: 1,
        to: 'cliente@example.com',
        toName: 'Cliente',
        subject: 'Cotización',
        status: 'ENVIADO',
        providerId: 'msg-1',
        error: null,
        createdBy: 'admin',
        createdAt: '2026-12-02T10:00:00',
      },
    ]);

    service.salud().subscribe((salud) => expect(salud.status).toBe('ok'));
    http.expectOne(`${environment.apiBaseUrl}/emails/health`).flush({ status: 'ok' });
  });
});
