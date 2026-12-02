import { HttpErrorResponse } from '@angular/common/http';

export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
}

export function mensajeDeError(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const cuerpo = error.error as Partial<ApiError> | null;
    if (cuerpo && typeof cuerpo.message === 'string' && cuerpo.message.trim()) {
      return cuerpo.message;
    }
    if (error.status === 0) {
      return 'No se pudo conectar con el servidor.';
    }
    if (error.status === 403) {
      return 'Tu perfil no tiene permiso para esta acción.';
    }
  }
  return 'Ocurrió un error inesperado. Intenta de nuevo.';
}
