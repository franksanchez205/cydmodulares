export type EstadoEmail = 'ENVIADO' | 'FALLIDO';

export interface EmailRequest {
  to: string;
  toName: string;
  subject: string;
  message: string;
}

export interface EmailResponse {
  success: boolean;
  message: string;
}

export interface EmailLog {
  id: number;
  to: string;
  toName: string;
  subject: string;
  status: EstadoEmail;
  providerId: string | null;
  error: string | null;
  createdBy: string;
  createdAt: string;
}
