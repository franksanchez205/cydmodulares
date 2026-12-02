import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  function crearServicio(): void {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  }

  beforeEach(() => {
    localStorage.clear();
    crearServicio();
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('inicia sin sesión cuando no hay nada almacenado', () => {
    expect(service.autenticado()).toBeFalse();
    expect(service.token()).toBeNull();
  });

  it('guarda la sesión al iniciar sesión correctamente', () => {
    service.login({ usuario: 'admin', password: 'Admin123*' }).subscribe();

    const peticion = http.expectOne(`${environment.apiBaseUrl}/auth/login`);
    expect(peticion.request.method).toBe('POST');
    peticion.flush({ token: 'jwt-123', usuario: 'admin', perfil: 'ADMINISTRADOR', nombre: 'Ana' });

    expect(service.autenticado()).toBeTrue();
    expect(service.token()).toBe('jwt-123');
    expect(service.esAdministrador()).toBeTrue();
    expect(localStorage.getItem('cyd.sesion')).toContain('jwt-123');
  });

  it('recupera una sesión válida almacenada', () => {
    localStorage.setItem(
      'cyd.sesion',
      JSON.stringify({ token: 'jwt-123', usuario: 'admin', perfil: 'ADMINISTRADOR', nombre: 'Ana' }),
    );

    crearServicio();

    expect(service.autenticado()).toBeTrue();
    expect(service.token()).toBe('jwt-123');
  });

  it('limpia la sesión al cerrar sesión', () => {
    localStorage.setItem(
      'cyd.sesion',
      JSON.stringify({ token: 'jwt-123', usuario: 'admin', perfil: 'ADMINISTRADOR', nombre: 'Ana' }),
    );

    crearServicio();
    service.logout(false);

    expect(service.autenticado()).toBeFalse();
    expect(localStorage.getItem('cyd.sesion')).toBeNull();
  });

  it('descarta una sesión almacenada corrupta', () => {
    localStorage.setItem('cyd.sesion', '{no-es-json');

    crearServicio();

    expect(service.autenticado()).toBeFalse();
    expect(localStorage.getItem('cyd.sesion')).toBeNull();
  });
});
