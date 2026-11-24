import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Order, OrderStatus } from '../../core/models/order.model';
import { Customer } from '../../core/models/customer.model';
import { Product } from '../../core/models/product.model';
import { OrderService } from '../../core/services/order.service';
import { CustomerService } from '../../core/services/customer.service';
import { ProductService } from '../../core/services/product.service';

@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './orders.component.html'
})
export class OrdersComponent implements OnInit {
  orders: Order[] = [];
  customers: Customer[] = [];
  products: Product[] = [];
  customerId: number | null = null;
  lines: { productId: number | null; quantity: number }[] = [{ productId: null, quantity: 1 }];
  message = '';

  constructor(
    private orderService: OrderService,
    private customerService: CustomerService,
    private productService: ProductService
  ) {}

  ngOnInit(): void {
    this.load();
    this.customerService.getAll().subscribe((c) => (this.customers = c));
    this.productService.getAll().subscribe((p) => (this.products = p));
  }

  load(): void {
    this.orderService.getAll().subscribe((o) => (this.orders = o));
  }

  addLine(): void {
    this.lines.push({ productId: null, quantity: 1 });
  }

  removeLine(i: number): void {
    this.lines.splice(i, 1);
  }

  submit(): void {
    if (!this.customerId) return;
    const items = this.lines
      .filter((l) => l.productId)
      .map((l) => ({ productId: l.productId, quantity: l.quantity }));
    if (items.length === 0) return;
    this.orderService.create({ customerId: this.customerId, items }).subscribe({
      next: () => {
        this.message = 'Commande creee';
        this.lines = [{ productId: null, quantity: 1 }];
        this.load();
      },
      error: (err) => (this.message = err?.error?.detail || 'Erreur')
    });
  }

  cancel(id: number): void {
    this.orderService.cancel(id).subscribe(() => this.load());
  }

  updateStatus(id: number, status: OrderStatus): void {
    this.orderService.updateStatus(id, status).subscribe(() => this.load());
  }

  statuses: OrderStatus[] = ['PENDING', 'CONFIRMED', 'PREPARING', 'READY', 'DELIVERED', 'CANCELLED'];
}