import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { Categoria, Cliente, Producto, Venta } from './pos.models';

export type { Categoria, Cliente, DetalleVenta, EstadoVenta, Producto, Venta } from './pos.models';

@Injectable({ providedIn: 'root' })
export class CategoriasService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/categorias`;

  listar(): Observable<Categoria[]> {
    return this.http.get<Categoria[]>(this.baseUrl);
  }

  crear(nombre: string): Observable<Categoria> {
    return this.http.post<Categoria>(this.baseUrl, { nombre });
  }

  actualizar(id: number, nombre: string): Observable<Categoria> {
    return this.http.put<Categoria>(`${this.baseUrl}/${id}`, { nombre });
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class ProductosService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/productos`;

  listar(): Observable<Producto[]> {
    return this.http.get<Producto[]>(this.baseUrl);
  }

  crear(request: Record<string, unknown>): Observable<Producto> {
    return this.http.post<Producto>(this.baseUrl, request);
  }

  actualizar(id: number, request: Record<string, unknown>): Observable<Producto> {
    return this.http.put<Producto>(`${this.baseUrl}/${id}`, request);
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class ClientesService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/clientes`;

  listar(filtro?: string): Observable<Cliente[]> {
    const params = filtro ? { filtro } : undefined;
    return this.http.get<Cliente[]>(this.baseUrl, { params });
  }

  crear(request: Record<string, unknown>): Observable<Cliente> {
    return this.http.post<Cliente>(this.baseUrl, request);
  }

  actualizar(id: number, request: Record<string, unknown>): Observable<Cliente> {
    return this.http.put<Cliente>(`${this.baseUrl}/${id}`, request);
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}

@Injectable({ providedIn: 'root' })
export class VentasService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiBaseUrl}/ventas`;

  listar(fechaInicial?: string, fechaFinal?: string): Observable<Venta[]> {
    let params: Record<string, string> = {};
    if (fechaInicial) {
      params = { ...params, fechaInicial };
    }
    if (fechaFinal) {
      params = { ...params, fechaFinal };
    }
    return this.http.get<Venta[]>(this.baseUrl, { params });
  }

  crear(request: Record<string, unknown>): Observable<Venta> {
    return this.http.post<Venta>(this.baseUrl, request);
  }

  anular(id: number): Observable<Venta> {
    return this.http.post<Venta>(`${this.baseUrl}/${id}/anular`, {});
  }

  factura(id: number): Observable<Blob> {
    return this.http.get(`${this.baseUrl}/${id}/factura`, { responseType: 'blob' });
  }

  enviarFacturaPorCorreo(
    id: number,
    request: { to: string; toName: string; message?: string },
  ): Observable<{ success: boolean; message: string }> {
    return this.http.post<{ success: boolean; message: string }>(
      `${this.baseUrl}/${id}/factura/email`,
      request,
    );
  }
}
