export type Perfil = 'ADMINISTRADOR' | 'ESPECIAL' | 'VENDEDOR';

export interface LoginRequest {
  usuario: string;
  password: string;
}

export interface LoginResponse {
  token: string;
  usuario: string;
  perfil: Perfil;
  nombre: string;
}

export interface Sesion {
  token: string;
  usuario: string;
  perfil: Perfil;
  nombre: string;
}
