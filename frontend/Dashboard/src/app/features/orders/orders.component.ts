import { Component, OnInit, computed, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Order, OrderStatus } from '../../core/models/order.model';
import { Customer } from '../../core/models/customer.model';
import { Product } from '../../core/models/product.model';
import { OrderService } from '../../core/services/order.service';
import { CustomerService } from '../../core/services/customer.service';
import { ProductService } from '../../core/services/product.service';
import { NotificationService } from '../../core/services/notification.service';
import { ModalComponent } from '../../shared/components/modal.component';
import { ConfirmDialogComponent } from '../../shared/components/confirm-dialog.component';

interface OrderLine {
  productId: number | null;
  quantity: number;
}

@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalComponent, ConfirmDialogComponent],
  templateUrl: './orders.component.html'
})
export class OrdersComponent implements OnInit {
  readonly orders = signal<Order[]>([]);
  readonly customers = signal<Customer[]>([]);
  readonly products = signal<Product[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly customerId = signal<number | null>(null);
  readonly lines = signal<OrderLine[]>([{ productId: null, quantity: 1 }]);
  readonly formOpen = signal(false);
  readonly pendingCancel = signal<Order | null>(null);

  readonly statuses: OrderStatus[] = ['PENDING', 'CONFIRMED', 'PREPARING', 'READY', 'DELIVERED', 'CANCELLED'];

  readonly cancelMessage = computed(() => {
    const order = this.pendingCancel();
    return order ? `Annuler la commande ${order.orderNumber} ? Le stock des articles sera réintégré.` : '';
  });

  constructor(
    private orderService: OrderService,
    private customerService: CustomerService,
    private productService: ProductService,
    private notifications: NotificationService
  ) {}

  ngOnInit(): void {
    this.load();
    this.customerService.getAll().subscribe({
      next: (c) => this.customers.set(c),
      error: () => this.notifications.error('Impossible de charger les clients.')
    });
    this.productService.getAll().subscribe({
      next: (p) => this.products.set(p),
      error: () => this.notifications.error('Impossible de charger les produits.')
    });
  }

  load(): void {
    this.loading.set(true);
    this.orderService.getAll().subscribe({
      next: (o) => {
        this.orders.set(o);
        this.loading.set(false);
      },
      error: (err) => {
        this.notifications.error(this.errorMessage(err));
        this.loading.set(false);
      }
    });
  }

  openCreate(): void {
    this.resetForm();
    this.formOpen.set(true);
  }

  closeForm(): void {
    this.formOpen.set(false);
    this.resetForm();
  }

  addLine(): void {
    this.lines.update((lines) => [...lines, { productId: null, quantity: 1 }]);
  }

  removeLine(index: number): void {
    this.lines.update((lines) => lines.filter((_, i) => i !== index));
  }

  updateLine(index: number, key: keyof OrderLine, value: number | null): void {
    this.lines.update((lines) =>
      lines.map((line, i) => (i === index ? { ...line, [key]: value } : line))
    );
  }

  submit(): void {
    if (this.saving()) {
      return;
    }
    const customerId = this.customerId();
    const items = this.lines()
      .filter((l) => l.productId !== null)
      .map((l) => ({ productId: l.productId as number, quantity: Number(l.quantity) || 1 }));

    if (!customerId) {
      this.notifications.error('Sélectionnez un client.');
      return;
    }
    if (items.length === 0) {
      this.notifications.error('Ajoutez au moins un produit à la commande.');
      return;
    }

    this.saving.set(true);
    this.orderService.create({ customerId, items }).subscribe({
      next: () => {
        this.notifications.success('Commande créée avec succès.');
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

  askCancel(order: Order): void {
    this.pendingCancel.set(order);
  }

  dismissCancel(): void {
    this.pendingCancel.set(null);
  }

  confirmCancel(): void {
    const order = this.pendingCancel();
    if (!order) {
      return;
    }
    this.pendingCancel.set(null);
    this.orderService.cancel(order.id).subscribe({
      next: () => {
        this.notifications.success('Commande annulée.');
        this.load();
      },
      error: (err) => this.notifications.error(this.errorMessage(err))
    });
  }

  updateStatus(order: Order, status: OrderStatus): void {
    this.orderService.updateStatus(order.id, status).subscribe({
      next: () => {
        this.notifications.success('Statut mis à jour.');
        this.load();
      },
      error: (err) => this.notifications.error(this.errorMessage(err))
    });
  }

  customerName(customerId: number): string {
    return this.customers().find((c) => c.id === customerId)?.fullName ?? `Client #${customerId}`;
  }

  statusLabel(status: OrderStatus): string {
    switch (status) {
      case 'PENDING': return 'En attente';
      case 'CONFIRMED': return 'Confirmée';
      case 'PREPARING': return 'En préparation';
      case 'READY': return 'Prête';
      case 'DELIVERED': return 'Livrée';
      case 'CANCELLED': return 'Annulée';
    }
  }

  statusClass(status: OrderStatus): string {
    switch (status) {
      case 'PENDING': return 'bg-amber-50 text-amber-700';
      case 'CONFIRMED': return 'bg-sky-50 text-sky-700';
      case 'PREPARING': return 'bg-indigo-50 text-indigo-700';
      case 'READY': return 'bg-violet-50 text-violet-700';
      case 'DELIVERED': return 'bg-emerald-50 text-emerald-700';
      case 'CANCELLED': return 'bg-rose-50 text-rose-700';
    }
  }

  private resetForm(): void {
    this.customerId.set(null);
    this.lines.set([{ productId: null, quantity: 1 }]);
  }

  private errorMessage(err: any): string {
    return err?.error?.detail || err?.error?.message || 'Une erreur est survenue.';
  }
}
