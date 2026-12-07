import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { ChatResponse, McpToolSummary } from '../models/banking.models';

@Injectable({ providedIn: 'root' })
export class ChatbotService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiBaseUrl}/chatbot`;

  ask(message: string, conversationId: string): Observable<ChatResponse> {
    return this.http.post<ChatResponse>(`${this.base}/ask`, { message, conversationId });
  }

  getTools(): Observable<McpToolSummary[]> {
    return this.http.get<McpToolSummary[]>(`${this.base}/tools`);
  }
}
