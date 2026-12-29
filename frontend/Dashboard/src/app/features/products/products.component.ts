import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Product, ProductRequest } from '../../core/models/product.model';
import { Category } from '../../core/models/category.model';
import { ProductService } from '../../core/services/product.service';
import { CategoryService } from '../../core/services/category.service';
import { NotificationService } from '../../core/services/notification.service';
import { ModalComponent } from '../../shared/components/modal.component';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog.component';

@Component({
  selector: 'app-products',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalComponent, ConfirmDialogComponent],
  templateUrl: './products.component.html'
})
export class ProductsComponent implements OnInit {
  readonly products = signal<Product[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly editingId = signal<number | null>(null);
  readonly search = signal('');
  readonly form = signal<ProductRequest>(this.emptyForm());
  readonly formOpen = signal(false);
  readonly pendingDelete = signal<Product | null>(null);

  readonly filteredProducts = computed(() => {
    const term = this.search().trim().toLowerCase();
    if (!term) {
      return this.products();
    }
    return this.products().filter((p) =>
      p.name.toLowerCase().includes(term) || p.sku.toLowerCase().includes(term)
    );
  });

  readonly deleteMessage = computed(() => {
    const product = this.pendingDelete();
    return product ? `Supprimer le produit « ${product.name} » ? Cette action est irréversible.` : '';
  });

  constructor(
    private productService: ProductService,
    private categoryService: CategoryService,
    private notifications: NotificationService
  ) {}

  ngOnInit(): void {
    this.load();
    this.categoryService.getAll().subscribe({
      next: (c) => this.categories.set(c),
      error: () => this.notifications.error('Impossible de charger les catégories.')
    });
  }

  load(): void {
    this.loading.set(true);
    this.productService.getAll().subscribe({
      next: (p) => {
        this.products.set(p);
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

  updateForm<K extends keyof ProductRequest>(key: K, value: ProductRequest[K]): void {
    this.form.update((f) => ({ ...f, [key]: value }));
  }

  submit(): void {
    if (this.saving()) {
      return;
    }
    const payload = this.form();
    if (!payload.sku.trim() || !payload.name.trim() || !payload.price || payload.price <= 0) {
      this.notifications.error('SKU, nom et prix (> 0) sont obligatoires.');
      return;
    }

    this.saving.set(true);
    const editingId = this.editingId();
    const request$ = editingId
      ? this.productService.update(editingId, payload)
      : this.productService.create(payload);

    request$.subscribe({
      next: () => {
        this.notifications.success(editingId ? 'Produit modifié.' : 'Produit ajouté.');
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

  edit(p: Product): void {
    this.editingId.set(p.id);
    this.form.set({
      sku: p.sku,
      name: p.name,
      description: p.description,
      price: p.price,
      categoryId: p.categoryId,
      active: p.active
    });
    this.formOpen.set(true);
  }

  askDelete(p: Product): void {
    this.pendingDelete.set(p);
  }

  cancelDelete(): void {
    this.pendingDelete.set(null);
  }

  confirmDelete(): void {
    const product = this.pendingDelete();
    if (!product) {
      return;
    }
    this.pendingDelete.set(null);
    this.productService.delete(product.id).subscribe({
      next: () => {
        this.notifications.success('Produit supprimé.');
        this.load();
      },
      error: (err) => this.notifications.error(this.errorMessage(err))
    });
  }

  reset(): void {
    this.editingId.set(null);
    this.form.set(this.emptyForm());
  }

  private emptyForm(): ProductRequest {
    return { sku: '', name: '', description: '', price: 0, categoryId: null, active: true };
  }

  private errorMessage(err: any): string {
    return err?.error?.detail || err?.error?.message || 'Une erreur est survenue.';
  }
}
