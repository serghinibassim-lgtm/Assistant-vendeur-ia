import { Component, ElementRef, OnDestroy, OnInit, ViewChild, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { ConversationService } from '../../core/services/conversation.service';
import { User } from '../../core/models/auth.model';
import {
  ChatMessage,
  Conversation,
  ConversationStatus
} from '../../core/models/conversation.model';

@Component({
  selector: 'app-inbox',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './inbox.component.html'
})
export class InboxComponent implements OnInit, OnDestroy {
  private static readonly POLL_MS = 5000;

  @ViewChild('messagesEnd') private messagesEnd?: ElementRef<HTMLDivElement>;

  readonly conversations = signal<Conversation[]>([]);
  readonly selected = signal<Conversation | null>(null);
  readonly messages = signal<ChatMessage[]>([]);
  readonly filter = signal<ConversationStatus | ''>('');
  readonly draft = signal('');
  readonly loading = signal(false);
  readonly sending = signal(false);
  readonly error = signal('');
  readonly currentUser = signal<User | null>(null);

  readonly statuses: ConversationStatus[] = ['AI_ACTIVE', 'WAITING_AGENT', 'HUMAN_ACTIVE', 'CLOSED'];

  readonly canTakeOver = computed(() => {
    const conversation = this.selected();
    return !!conversation
      && !!this.currentUser()
      && conversation.status !== 'HUMAN_ACTIVE'
      && conversation.status !== 'CLOSED';
  });

  readonly canRelease = computed(() => {
    const status = this.selected()?.status;
    return status === 'WAITING_AGENT' || status === 'HUMAN_ACTIVE';
  });

  readonly isClosed = computed(() => this.selected()?.status === 'CLOSED');

  private timer?: ReturnType<typeof setInterval>;

  constructor(
    private conversationService: ConversationService,
    private auth: AuthService
  ) {}

  ngOnInit(): void {
    this.auth.me().subscribe({
      next: (user) => this.currentUser.set(user),
      error: () => this.currentUser.set(null)
    });
    this.loadConversations(true);
    this.timer = setInterval(() => this.refresh(), InboxComponent.POLL_MS);
  }

  ngOnDestroy(): void {
    if (this.timer) {
      clearInterval(this.timer);
    }
  }

  loadConversations(selectFirst = false): void {
    this.loading.set(true);
    this.conversationService.getAll(this.filter() || undefined).subscribe({
      next: (list) => {
        this.conversations.set(list);
        const current = this.selected();
        if (current) {
          const updated = list.find((c) => c.id === current.id);
          if (updated) {
            this.selected.set(updated);
          } else {
            this.selected.set(null);
            this.messages.set([]);
          }
        }
        if (!this.selected() && selectFirst && list.length > 0) {
          this.select(list[0]);
        }
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(this.errorMessage(err));
        this.loading.set(false);
      }
    });
  }

  changeFilter(status: ConversationStatus | ''): void {
    this.filter.set(status);
    this.selected.set(null);
    this.messages.set([]);
    this.loadConversations(true);
  }

  select(conversation: Conversation): void {
    this.selected.set(conversation);
    this.messages.set([]);
    this.error.set('');
    this.loadMessages(conversation.id, false);
  }

  send(): void {
    const conversation = this.selected();
    const content = this.draft().trim();
    if (!conversation || !content || this.sending() || this.isClosed()) {
      return;
    }

    this.sending.set(true);
    this.error.set('');
    this.conversationService.sendHumanMessage(conversation.id, content).subscribe({
      next: () => {
        this.draft.set('');
        this.loadMessages(conversation.id, true);
        this.loadConversations();
      },
      error: (err) => {
        this.error.set(this.errorMessage(err));
        this.sending.set(false);
      },
      complete: () => this.sending.set(false)
    });
  }

  onReplyKeydown(event: KeyboardEvent): void {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      this.send();
    }
  }

  takeOver(): void {
    const conversation = this.selected();
    const user = this.currentUser();
    if (!conversation || !user) {
      this.error.set('Utilisateur courant indisponible.');
      return;
    }
    this.conversationService.assignAgent(conversation.id, user.id).subscribe({
      next: (updated) => this.applyConversation(updated),
      error: (err) => this.error.set(this.errorMessage(err))
    });
  }

  releaseToAi(): void {
    this.updateStatus('AI_ACTIVE');
  }

  closeConversation(): void {
    if (confirm('Cloturer cette conversation ?')) {
      this.updateStatus('CLOSED');
    }
  }

  senderLabel(message: ChatMessage): string {
    switch (message.senderType) {
      case 'CUSTOMER':
        return this.selected()?.customerName || 'Client';
      case 'AI':
        return 'Assistant IA';
      case 'HUMAN':
        return message.sentByName || 'Vendeur';
      default:
        return 'Systeme';
    }
  }

  bubbleClass(message: ChatMessage): string {
    switch (message.senderType) {
      case 'CUSTOMER':
        return 'bg-gray-100 text-gray-900';
      case 'AI':
        return 'bg-blue-50 text-blue-900';
      case 'HUMAN':
        return 'bg-blue-600 text-white';
      default:
        return 'bg-amber-50 text-amber-900';
    }
  }

  statusLabel(status: ConversationStatus): string {
    switch (status) {
      case 'AI_ACTIVE':
        return 'IA active';
      case 'WAITING_AGENT':
        return 'En attente';
      case 'HUMAN_ACTIVE':
        return 'Humain';
      case 'CLOSED':
        return 'Cloturee';
    }
  }

  statusClass(status: ConversationStatus): string {
    switch (status) {
      case 'AI_ACTIVE':
        return 'bg-green-100 text-green-700';
      case 'WAITING_AGENT':
        return 'bg-amber-100 text-amber-700';
      case 'HUMAN_ACTIVE':
        return 'bg-blue-100 text-blue-700';
      case 'CLOSED':
        return 'bg-gray-200 text-gray-600';
    }
  }

  private updateStatus(status: ConversationStatus): void {
    const conversation = this.selected();
    if (!conversation) {
      return;
    }
    this.conversationService.updateStatus(conversation.id, status).subscribe({
      next: (updated) => this.applyConversation(updated),
      error: (err) => this.error.set(this.errorMessage(err))
    });
  }

  private applyConversation(updated: Conversation): void {
    this.selected.set(updated);
    this.conversations.update((list) => list.map((c) => (c.id === updated.id ? updated : c)));
  }

  private loadMessages(conversationId: number, silent: boolean): void {
    this.conversationService.getMessages(conversationId).subscribe({
      next: (messages) => {
        if (this.selected()?.id === conversationId) {
          this.messages.set(messages);
          this.scrollToBottom();
        }
      },
      error: (err) => {
        if (!silent) {
          this.error.set(this.errorMessage(err));
        }
      }
    });
  }

  private refresh(): void {
    this.conversationService.getAll(this.filter() || undefined).subscribe({
      next: (list) => {
        this.conversations.set(list);
        const current = this.selected();
        if (!current) {
          return;
        }
        const updated = list.find((c) => c.id === current.id);
        if (updated) {
          this.selected.set(updated);
        }
        this.loadMessages(current.id, true);
      },
      error: () => {
        // Les erreurs de polling ne doivent pas polluer l'ecran.
      }
    });
  }

  private scrollToBottom(): void {
    setTimeout(() => this.messagesEnd?.nativeElement.scrollIntoView({ behavior: 'smooth' }), 50);
  }

  private errorMessage(err: any): string {
    return err?.error?.detail || err?.error?.message || err?.message || 'Une erreur est survenue.';
  }
}
