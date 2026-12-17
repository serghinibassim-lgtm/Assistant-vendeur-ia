import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ChatMessage, Conversation, ConversationStatus } from '../models/conversation.model';

@Injectable({ providedIn: 'root' })
export class ConversationService {
  private readonly url = `${environment.apiUrl}/conversations`;

  constructor(private http: HttpClient) {}

  getAll(status?: ConversationStatus): Observable<Conversation[]> {
    return this.http.get<Conversation[]>(this.url, {
      params: status ? { status } : {}
    });
  }

  getById(id: number): Observable<Conversation> {
    return this.http.get<Conversation>(`${this.url}/${id}`);
  }

  getMessages(id: number): Observable<ChatMessage[]> {
    return this.http.get<ChatMessage[]>(`${this.url}/${id}/messages`);
  }

  sendHumanMessage(id: number, content: string): Observable<ChatMessage> {
    return this.http.post<ChatMessage>(`${this.url}/${id}/messages`, {
      senderType: 'HUMAN',
      messageType: 'TEXT',
      content
    });
  }

  updateStatus(id: number, status: ConversationStatus): Observable<Conversation> {
    return this.http.patch<Conversation>(`${this.url}/${id}/status`, null, {
      params: { status }
    });
  }

  assignAgent(id: number, agentId: string): Observable<Conversation> {
    return this.http.patch<Conversation>(`${this.url}/${id}/assign`, null, {
      params: { agentId }
    });
  }
}
