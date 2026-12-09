import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Perfil } from '../auth/auth.models';

export interface Usuario {
  id: number;
  nombre: string;
  usuario: string;
  email: string | null;
  perfil: Perfil;
  estado: number;
  foto: string | null;
  ultimoLogin: string | null;
  fechaCreacion: string;
}

export interface UsuarioRequest {
  nombre: string;
  usuario: string;
  email: string;
  password: string;
  perfil: Perfil;
}

export interface UsuarioUpdateRequest {
  nombre: string;
  email: string | null;
  password: string | null;
  perfil: Perfil;
}

@Injectable({ providedIn: 'root' })
export class UsuariosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/usuarios`;

  listar(): Observable<Usuario[]> {
    return this.http.get<Usuario[]>(this.baseUrl);
  }

  crear(request: UsuarioRequest): Observable<Usuario> {
    return this.http.post<Usuario>(this.baseUrl, request);
  }

  actualizar(id: number, request: UsuarioUpdateRequest): Observable<Usuario> {
    return this.http.put<Usuario>(`${this.baseUrl}/${id}`, request);
  }

  cambiarEstado(id: number, estado: number): Observable<Usuario> {
    return this.http.patch<Usuario>(`${this.baseUrl}/${id}/estado`, { estado });
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
