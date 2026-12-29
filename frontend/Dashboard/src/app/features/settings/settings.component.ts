import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AssistantSettings } from '../../core/models/assistant-settings.model';
import { AssistantSettingsService } from '../../core/services/assistant-settings.service';
import { AuthService } from '../../core/services/auth.service';
import { NotificationService } from '../../core/services/notification.service';

@Component({
  selector: 'app-settings',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './settings.component.html'
})
export class SettingsComponent implements OnInit {
  readonly settings = signal<AssistantSettings | null>(null);
  readonly isAdmin = signal(false);
  readonly saving = signal(false);

  constructor(
    private assistantSettingsService: AssistantSettingsService,
    private auth: AuthService,
    private notifications: NotificationService
  ) {}

  ngOnInit(): void {
    this.auth.me().subscribe({
      next: (user) => this.isAdmin.set(user.roles.includes('ROLE_ADMIN')),
      error: () => this.isAdmin.set(false)
    });
    this.assistantSettingsService.get().subscribe({
      next: (settings) => this.settings.set(settings),
      error: (err) => this.notifications.error(this.errorMessage(err))
    });
  }

  update<K extends keyof AssistantSettings>(key: K, value: AssistantSettings[K]): void {
    const current = this.settings();
    if (current) {
      this.settings.set({ ...current, [key]: value });
    }
  }

  updateNumber<K extends keyof AssistantSettings>(key: K, value: string): void {
    const parsed = Number(value);
    if (!Number.isNaN(parsed)) {
      this.update(key, parsed as AssistantSettings[K]);
    }
  }

  save(): void {
    const current = this.settings();
    if (!current || !this.isAdmin() || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.assistantSettingsService.update(current).subscribe({
      next: (settings) => {
        this.settings.set(settings);
        this.notifications.success('Paramètres enregistrés.');
        this.saving.set(false);
      },
      error: (err) => {
        this.notifications.error(this.errorMessage(err));
        this.saving.set(false);
      }
    });
  }

  private errorMessage(err: any): string {
    return err?.error?.detail || err?.error?.message || err?.message || 'Une erreur est survenue.';
  }
}
