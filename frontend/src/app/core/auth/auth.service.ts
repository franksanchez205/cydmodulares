import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, map, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { LoginRequest, LoginResponse, Perfil, Sesion } from './auth.models';

const STORAGE_KEY = 'cyd.sesion';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly _sesion = signal<Sesion | null>(this.leerSesion());
  readonly sesion = this._sesion.asReadonly();
  readonly autenticado = computed(() => this._sesion() !== null);
  readonly perfil = computed<Perfil | null>(() => this._sesion()?.perfil ?? null);
  readonly nombre = computed(() => this._sesion()?.nombre ?? '');
  readonly esAdministrador = computed(() => this.perfil() === 'ADMINISTRADOR');
  readonly iniciales = computed(() => {
    const nombre = this.nombre().trim();
    if (!nombre) {
      return 'CY';
    }
    return nombre
      .split(/\s+/)
      .slice(0, 2)
      .map((parte) => parte.charAt(0).toUpperCase())
      .join('');
  });

  login(credenciales: LoginRequest): Observable<Sesion> {
    return this.http
      .post<LoginResponse>(`${environment.apiBaseUrl}/auth/login`, credenciales)
      .pipe(
        map((respuesta) => ({
          token: respuesta.token,
          usuario: respuesta.usuario,
          perfil: respuesta.perfil,
          nombre: respuesta.nombre,
        })),
        tap((sesion) => this.guardar(sesion)),
      );
  }

  token(): string | null {
    return this._sesion()?.token ?? null;
  }

  solicitarRecuperacion(email: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(
      `${environment.apiBaseUrl}/auth/password-reset/request`,
      { email },
    );
  }

  restablecerPassword(token: string, password: string): Observable<void> {
    return this.http.post<void>(`${environment.apiBaseUrl}/auth/password-reset/confirm`, {
      token,
      password,
    });
  }

  logout(redirigir = true): void {
    this._sesion.set(null);
    localStorage.removeItem(STORAGE_KEY);
    if (redirigir) {
      void this.router.navigate(['/login']);
    }
  }

  private guardar(sesion: Sesion): void {
    this._sesion.set(sesion);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(sesion));
  }

  private leerSesion(): Sesion | null {
    try {
      const crudo = localStorage.getItem(STORAGE_KEY);
      if (!crudo) {
        return null;
      }
      const sesion = JSON.parse(crudo) as Partial<Sesion>;
      if (!sesion.token || !sesion.usuario || !sesion.perfil) {
        localStorage.removeItem(STORAGE_KEY);
        return null;
      }
      return sesion as Sesion;
    } catch {
      localStorage.removeItem(STORAGE_KEY);
      return null;
    }
  }
}
