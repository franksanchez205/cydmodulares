export type ChatRole = 'user' | 'assistant';

export interface MensajeHistorial {
  role: ChatRole;
  content: string;
}

export interface ChatRequest {
  message: string;
  historial: MensajeHistorial[];
  buscarWeb?: boolean;
}

export interface SourceCitation {
  source: string;
  section: string;
  snippet: string;
}

export interface ChatResponse {
  id: number;
  answer: string;
  citations: SourceCitation[];
  provider: string;
  grounded: boolean;
}

export interface ResumenEjecutivoRequest {
  desde: string;
  hasta: string;
}

export interface ResumenEjecutivoResponse {
  periodo: string;
  resumen: string;
  consolidado: string;
  analisis: string;
  proveedor: string;
}
