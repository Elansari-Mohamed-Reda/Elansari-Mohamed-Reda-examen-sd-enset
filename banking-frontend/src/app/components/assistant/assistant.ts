import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { McpToolSummary } from '../../models/banking.models';
import { ChatbotService } from '../../services/chatbot.service';

interface ChatMessageItem {
  sender: 'user' | 'assistant' | 'error';
  text: string;
  mode?: 'LLM' | 'DEMO_LOCAL';
  toolsCalled?: string[];
  mcpTrace?: string[];
  timestamp: string;
}

@Component({
  selector: 'app-assistant',
  imports: [FormsModule, DatePipe],
  templateUrl: './assistant.html',
})
export class Assistant implements OnInit {
  private readonly chatbotService = inject(ChatbotService);

  readonly messages = signal<ChatMessageItem[]>([
    {
      sender: 'assistant',
      text: 'Bonjour ! Je suis votre assistant bancaire MCP (lecture seule). Posez-moi une question sur vos bénéficiaires ou vos virements.',
      timestamp: new Date().toISOString(),
    },
  ]);
  readonly tools = signal<McpToolSummary[]>([]);
  readonly loading = signal(false);
  readonly toolsError = signal('');
  inputMessage = '';
  private readonly conversationId = crypto.randomUUID();

  readonly suggestions = [
    'Lister mes bénéficiaires',
    'Afficher mes virements',
    'Quels sont mes virements en attente ?',
    'Historique des virements exécutés',
  ];

  ngOnInit(): void {
    this.chatbotService.getTools().subscribe({
      next: (data) => this.tools.set(data),
      error: () => this.toolsError.set('Outils MCP indisponibles pour le moment (vérifiez les services backend).'),
    });
  }

  sendSuggestion(text: string): void {
    this.inputMessage = text;
    this.send();
  }

  send(): void {
    const trimmed = this.inputMessage.trim();
    if (!trimmed || this.loading()) {
      return;
    }

    this.messages.update((list) => [
      ...list,
      { sender: 'user', text: trimmed, timestamp: new Date().toISOString() },
    ]);
    this.inputMessage = '';
    this.loading.set(true);

    this.chatbotService.ask(trimmed, this.conversationId).subscribe({
      next: (res) => {
        this.messages.update((list) => [
          ...list,
          {
            sender: 'assistant',
            text: res.reply,
            mode: res.mode,
            toolsCalled: res.toolsCalled,
            mcpTrace: res.mcpTrace,
            timestamp: res.timestamp,
          },
        ]);
        this.loading.set(false);
      },
      error: (err) => {
        this.messages.update((list) => [
          ...list,
          {
            sender: 'error',
            text: err?.error || 'Erreur de communication avec le service conversationnel MCP.',
            timestamp: new Date().toISOString(),
          },
        ]);
        this.loading.set(false);
      },
    });
  }
}
