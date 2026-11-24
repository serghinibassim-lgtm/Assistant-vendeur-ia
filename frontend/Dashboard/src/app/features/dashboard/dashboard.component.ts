import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ProductService } from '../../core/services/product.service';
import { OrderService } from '../../core/services/order.service';
import { CustomerService } from '../../core/services/customer.service';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './dashboard.component.html'
})
export class DashboardComponent implements OnInit {
  products = 0;
  orders = 0;
  customers = 0;
  loading = true;

  constructor(
    private productService: ProductService,
    private orderService: OrderService,
    private customerService: CustomerService
  ) {}

  ngOnInit(): void {
    this.productService.getAll().subscribe((p) => (this.products = p.length));
    this.orderService.getAll().subscribe((o) => (this.orders = o.length));
    this.customerService.getAll().subscribe((c) => {
      this.customers = c.length;
      this.loading = false;
    });
  }
}