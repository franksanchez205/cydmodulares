export type ChatRole = 'user' | 'assistant';

export interface MensajeHistorial {
  role: ChatRole;
  content: string;
}

export interface ChatRequest {
  message: string;
  historial: MensajeHistorial[];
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
