import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ProductService } from '../../core/services/product.service';
import { OrderService } from '../../core/services/order.service';
import { CustomerService } from '../../core/services/customer.service';
import { NotificationService } from '../../core/services/notification.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './dashboard.component.html'
})
export class DashboardComponent implements OnInit {
  readonly products = signal(0);
  readonly orders = signal(0);
  readonly customers = signal(0);
  readonly loading = signal(true);

  constructor(
    private productService: ProductService,
    private orderService: OrderService,
    private customerService: CustomerService,
    private notifications: NotificationService
  ) {}

  ngOnInit(): void {
    let pending = 3;
    let notified = false;
    const done = () => {
      pending -= 1;
      if (pending === 0) {
        this.loading.set(false);
      }
    };
    const fail = () => {
      if (!notified) {
        notified = true;
        this.notifications.error('Certaines données sont indisponibles.');
      }
      done();
    };

    this.productService.getAll().subscribe({
      next: (p) => { this.products.set(p.length); done(); },
      error: fail
    });
    this.orderService.getAll().subscribe({
      next: (o) => { this.orders.set(o.length); done(); },
      error: fail
    });
    this.customerService.getAll().subscribe({
      next: (c) => { this.customers.set(c.length); done(); },
      error: fail
    });
  }
}
