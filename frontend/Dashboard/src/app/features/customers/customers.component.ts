import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Customer } from '../../core/models/customer.model';
import { CustomerService } from '../../core/services/customer.service';
import { NotificationService } from '../../core/services/notification.service';
import { ModalComponent } from '../../shared/components/modal.component';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog.component';

type CustomerForm = Omit<Customer, 'id'>;

@Component({
  selector: 'app-customers',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalComponent, ConfirmDialogComponent],
  templateUrl: './customers.component.html'
})
export class CustomersComponent implements OnInit {
  readonly customers = signal<Customer[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly editingId = signal<number | null>(null);
  readonly form = signal<CustomerForm>(this.emptyForm());
  readonly formOpen = signal(false);
  readonly pendingDelete = signal<Customer | null>(null);

  readonly deleteMessage = computed(() => {
    const customer = this.pendingDelete();
    return customer
      ? `Supprimer le client « ${customer.fullName} » ? Ses commandes et conversations seront aussi supprimées.`
      : '';
  });

  constructor(private service: CustomerService, private notifications: NotificationService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.service.getAll().subscribe({
      next: (c) => {
        this.customers.set(c);
        this.loading.set(false);
      },
      error: (err) => {
        this.notifications.error(this.errorMessage(err));
        this.loading.set(false);
      }
    });
  }

  openCreate(): void {
    this.reset();
    this.formOpen.set(true);
  }

  closeForm(): void {
    this.formOpen.set(false);
    this.reset();
  }

  updateForm<K extends keyof CustomerForm>(key: K, value: CustomerForm[K]): void {
    this.form.update((f) => ({ ...f, [key]: value || null }));
  }

  submit(): void {
    if (this.saving()) {
      return;
    }
    const payload = this.form();
    if (!payload.fullName?.trim()) {
      this.notifications.error('Le nom est obligatoire.');
      return;
    }

    this.saving.set(true);
    const editingId = this.editingId();
    const request$ = editingId
      ? this.service.update(editingId, payload)
      : this.service.create(payload);

    request$.subscribe({
      next: () => {
        this.notifications.success(editingId ? 'Client modifié.' : 'Client ajouté.');
        this.saving.set(false);
        this.closeForm();
        this.load();
      },
      error: (err) => {
        this.notifications.error(this.errorMessage(err));
        this.saving.set(false);
      }
    });
  }

  edit(c: Customer): void {
    this.editingId.set(c.id);
    this.form.set({
      fullName: c.fullName,
      telegramChatId: c.telegramChatId,
      telegramUsername: c.telegramUsername,
      phoneNumber: c.phoneNumber
    });
    this.formOpen.set(true);
  }

  askDelete(c: Customer): void {
    this.pendingDelete.set(c);
  }

  cancelDelete(): void {
    this.pendingDelete.set(null);
  }

  confirmDelete(): void {
    const customer = this.pendingDelete();
    if (!customer) {
      return;
    }
    this.pendingDelete.set(null);
    this.service.delete(customer.id).subscribe({
      next: () => {
        this.notifications.success('Client supprimé.');
        this.load();
      },
      error: (err) => this.notifications.error(this.errorMessage(err))
    });
  }

  reset(): void {
    this.editingId.set(null);
    this.form.set(this.emptyForm());
  }

  private emptyForm(): CustomerForm {
    return { fullName: '', telegramChatId: null, telegramUsername: null, phoneNumber: null };
  }

  private errorMessage(err: any): string {
    return err?.error?.detail || err?.error?.message || 'Une erreur est survenue.';
  }
}
