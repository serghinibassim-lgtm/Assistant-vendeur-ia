import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Product } from '../../core/models/product.model';
import { Category } from '../../core/models/category.model';
import { Stock, StockMovement, StockMovementRequest } from '../../core/models/stock.model';
import { ProductService } from '../../core/services/product.service';
import { CategoryService } from '../../core/services/category.service';
import { StockService } from '../../core/services/stock.service';
import { NotificationService } from '../../core/services/notification.service';
import { ModalComponent } from '../../shared/components/modal.component';

interface StockRow {
  product: Product;
  quantity: number;
  minimumQuantity: number;
}

@Component({
  selector: 'app-stock',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalComponent],
  templateUrl: './stock.component.html'
})
export class StockComponent implements OnInit {
  readonly products = signal<Product[]>([]);
  readonly categories = signal<Category[]>([]);
  readonly stocks = signal<Stock[]>([]);
  readonly categoryFilter = signal<number | null>(null);
  readonly search = signal('');
  readonly loading = signal(true);

  readonly selectedProductId = signal<number | null>(null);
  readonly selectedProduct = computed(
    () => this.products().find((p) => p.id === this.selectedProductId()) ?? null
  );
  readonly stock = signal<Stock | null>(null);
  readonly movements = signal<StockMovement[]>([]);

  readonly movementModalOpen = signal(false);
  readonly movement = signal<StockMovementRequest>({ type: 'IN', quantity: 1, reason: '' });
  readonly formError = signal('');
  readonly saving = signal(false);

  readonly rows = computed<StockRow[]>(() => {
    const stockByProduct = new Map(this.stocks().map((s) => [s.productId, s]));
    const categoryId = this.categoryFilter();
    const term = this.search().trim().toLowerCase();
    return this.products()
      .filter((p) => categoryId === null || p.categoryId === categoryId)
      .filter((p) => !term || p.name.toLowerCase().includes(term) || p.sku.toLowerCase().includes(term))
      .map((p) => {
        const s = stockByProduct.get(p.id);
        return { product: p, quantity: s?.quantity ?? 0, minimumQuantity: s?.minimumQuantity ?? 0 };
      });
  });

  readonly totalUnits = computed(() => this.rows().reduce((sum, r) => sum + r.quantity, 0));
  readonly lowStockCount = computed(
    () => this.rows().filter((r) => r.quantity > 0 && r.quantity <= r.minimumQuantity).length
  );
  readonly outOfStockCount = computed(() => this.rows().filter((r) => r.quantity <= 0).length);

  constructor(
    private productService: ProductService,
    private categoryService: CategoryService,
    private stockService: StockService,
    private notifications: NotificationService
  ) {}

  ngOnInit(): void {
    this.loadAll();
  }

  loadAll(): void {
    this.loading.set(true);
    let pending = 3;
    const done = () => {
      pending -= 1;
      if (pending === 0) {
        this.loading.set(false);
      }
    };

    this.productService.getAll().subscribe({
      next: (p) => {
        this.products.set(p);
        done();
      },
      error: () => {
        this.notifications.error('Impossible de charger les produits.');
        done();
      }
    });
    this.categoryService.getAll().subscribe({
      next: (c) => {
        this.categories.set(c);
        done();
      },
      error: () => done()
    });
    this.stockService.getAll().subscribe({
      next: (s) => {
        this.stocks.set(s);
        done();
      },
      error: () => {
        this.notifications.error('Impossible de charger les stocks.');
        done();
      }
    });
  }

  selectProduct(productId: number): void {
    if (this.selectedProductId() === productId) {
      this.selectedProductId.set(null);
      this.stock.set(null);
      this.movements.set([]);
      return;
    }
    this.selectedProductId.set(productId);
    this.stock.set(null);
    this.movements.set([]);
    this.loadDetail(productId);
  }

  openMovement(productId: number): void {
    this.selectedProductId.set(productId);
    this.stock.set(null);
    this.movements.set([]);
    this.loadDetail(productId);
    this.movement.set({ type: 'IN', quantity: 1, reason: '' });
    this.formError.set('');
    this.movementModalOpen.set(true);
  }

  closeMovement(): void {
    this.movementModalOpen.set(false);
    this.formError.set('');
  }

  updateMovement<K extends keyof StockMovementRequest>(key: K, value: StockMovementRequest[K]): void {
    this.movement.update((m) => ({ ...m, [key]: value }));
  }

  submitMovement(): void {
    const productId = this.selectedProductId();
    if (!productId || this.saving()) {
      return;
    }
    const payload = this.movement();
    if (!payload.quantity || payload.quantity < 1) {
      this.formError.set('La quantité doit être supérieure à 0.');
      return;
    }

    this.saving.set(true);
    this.formError.set('');
    this.stockService.move(productId, payload).subscribe({
      next: (s) => {
        this.stock.set(s);
        this.stocks.update((list) => {
          const exists = list.some((x) => x.productId === s.productId);
          return exists ? list.map((x) => (x.productId === s.productId ? s : x)) : [...list, s];
        });
        this.notifications.success('Mouvement enregistré.');
        this.movement.set({ type: 'IN', quantity: 1, reason: '' });
        this.saving.set(false);
        this.movementModalOpen.set(false);
        this.loadDetail(productId);
      },
      error: (err) => {
        this.formError.set(err?.error?.detail || 'Une erreur est survenue.');
        this.saving.set(false);
      }
    });
  }

  statusLabel(row: StockRow): string {
    if (row.quantity <= 0) {
      return 'Rupture';
    }
    return row.quantity <= row.minimumQuantity ? 'Stock faible' : 'En stock';
  }

  statusClass(row: StockRow): string {
    if (row.quantity <= 0) {
      return 'bg-rose-50 text-rose-700';
    }
    return row.quantity <= row.minimumQuantity
      ? 'bg-amber-50 text-amber-700'
      : 'bg-emerald-50 text-emerald-700';
  }

  private loadDetail(productId: number): void {
    this.stockService.get(productId).subscribe({
      next: (s) => {
        if (this.selectedProductId() === productId) {
          this.stock.set(s);
        }
      },
      error: () => {
        if (this.selectedProductId() === productId) {
          this.stock.set(null);
        }
      }
    });
    this.stockService.movements(productId).subscribe({
      next: (m) => {
        if (this.selectedProductId() === productId) {
          this.movements.set(m);
        }
      },
      error: () => {
        if (this.selectedProductId() === productId) {
          this.movements.set([]);
        }
      }
    });
  }
}
