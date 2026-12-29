import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Category, CategoryRequest } from '../../core/models/category.model';
import { CategoryService } from '../../core/services/category.service';
import { NotificationService } from '../../core/services/notification.service';
import { ModalComponent } from '../../shared/components/modal.component';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog.component';

@Component({
  selector: 'app-categories',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalComponent, ConfirmDialogComponent],
  templateUrl: './categories.component.html'
})
export class CategoriesComponent implements OnInit {
  readonly categories = signal<Category[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly editingId = signal<number | null>(null);
  readonly form = signal<CategoryRequest>({ name: '', description: '' });
  readonly formOpen = signal(false);
  readonly pendingDelete = signal<Category | null>(null);

  readonly deleteMessage = computed(() => {
    const category = this.pendingDelete();
    return category ? `Supprimer la catégorie « ${category.name} » ? Cette action est irréversible.` : '';
  });

  constructor(private service: CategoryService, private notifications: NotificationService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.service.getAll().subscribe({
      next: (c) => {
        this.categories.set(c);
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

  updateForm<K extends keyof CategoryRequest>(key: K, value: CategoryRequest[K]): void {
    this.form.update((f) => ({ ...f, [key]: value }));
  }

  submit(): void {
    if (this.saving()) {
      return;
    }
    const payload = this.form();
    if (!payload.name.trim()) {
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
        this.notifications.success(editingId ? 'Catégorie modifiée.' : 'Catégorie ajoutée.');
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

  edit(c: Category): void {
    this.editingId.set(c.id);
    this.form.set({ name: c.name, description: c.description ?? '' });
    this.formOpen.set(true);
  }

  askDelete(c: Category): void {
    this.pendingDelete.set(c);
  }

  cancelDelete(): void {
    this.pendingDelete.set(null);
  }

  confirmDelete(): void {
    const category = this.pendingDelete();
    if (!category) {
      return;
    }
    this.pendingDelete.set(null);
    this.service.delete(category.id).subscribe({
      next: () => {
        this.notifications.success('Catégorie supprimée.');
        this.load();
      },
      error: (err) => this.notifications.error(this.errorMessage(err))
    });
  }

  reset(): void {
    this.editingId.set(null);
    this.form.set({ name: '', description: '' });
  }

  private errorMessage(err: any): string {
    return err?.error?.detail || err?.error?.message || 'Une erreur est survenue.';
  }
}
