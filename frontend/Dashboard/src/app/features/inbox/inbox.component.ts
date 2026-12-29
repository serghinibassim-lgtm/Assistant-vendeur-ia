import { Component, ElementRef, OnDestroy, OnInit, ViewChild, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { ConversationService } from '../../core/services/conversation.service';
import { NotificationService } from '../../core/services/notification.service';
import { User } from '../../core/models/auth.model';
import {
  ChatMessage,
  Conversation,
  ConversationStatus
} from '../../core/models/conversation.model';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog.component';

@Component({
  selector: 'app-inbox',
  standalone: true,
  imports: [CommonModule, FormsModule, ConfirmDialogComponent],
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
  readonly currentUser = signal<User | null>(null);
  readonly confirmClose = signal(false);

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
    private auth: AuthService,
    private notifications: NotificationService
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
        this.notifications.error(this.errorMessage(err));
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
    this.loadMessages(conversation.id, false);
  }

  send(): void {
    const conversation = this.selected();
    const content = this.draft().trim();
    if (!conversation || !content || this.sending() || this.isClosed()) {
      return;
    }

    this.sending.set(true);
    this.conversationService.sendHumanMessage(conversation.id, content).subscribe({
      next: () => {
        this.draft.set('');
        this.loadMessages(conversation.id, true);
        this.loadConversations();
      },
      error: (err) => {
        this.notifications.error(this.errorMessage(err));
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
      this.notifications.error('Utilisateur courant indisponible.');
      return;
    }
    this.conversationService.assignAgent(conversation.id, user.id).subscribe({
      next: (updated) => this.applyConversation(updated),
      error: (err) => this.notifications.error(this.errorMessage(err))
    });
  }

  releaseToAi(): void {
    this.updateStatus('AI_ACTIVE');
  }

  closeConversation(): void {
    this.confirmClose.set(true);
  }

  dismissClose(): void {
    this.confirmClose.set(false);
  }

  confirmCloseConversation(): void {
    this.confirmClose.set(false);
    this.updateStatus('CLOSED');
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
        return 'border border-slate-200 bg-white text-slate-800';
      case 'AI':
        return 'border border-indigo-100 bg-indigo-50 text-indigo-900';
      case 'HUMAN':
        return 'bg-indigo-600 text-white shadow-sm shadow-indigo-600/20';
      default:
        return 'border border-amber-200 bg-amber-50 text-amber-800';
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
        return 'bg-emerald-50 text-emerald-700';
      case 'WAITING_AGENT':
        return 'bg-amber-50 text-amber-700';
      case 'HUMAN_ACTIVE':
        return 'bg-indigo-50 text-indigo-700';
      case 'CLOSED':
        return 'bg-slate-100 text-slate-500';
    }
  }

  private updateStatus(status: ConversationStatus): void {
    const conversation = this.selected();
    if (!conversation) {
      return;
    }
    this.conversationService.updateStatus(conversation.id, status).subscribe({
      next: (updated) => this.applyConversation(updated),
      error: (err) => this.notifications.error(this.errorMessage(err))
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
          this.notifications.error(this.errorMessage(err));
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
