import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Product } from '../../core/models/product.model';
import { Stock } from '../../core/models/stock.model';
import { StockMovementRequest } from '../../core/models/stock.model';
import { ProductService } from '../../core/services/product.service';
import { StockService } from '../../core/services/stock.service';

@Component({
  selector: 'app-stock',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './stock.component.html'
})
export class StockComponent implements OnInit {
  products: Product[] = [];
  selectedProductId: number | null = null;
  stock: Stock | null = null;
  movement: StockMovementRequest = { type: 'IN', quantity: 1, reason: '' };
  message = '';

  constructor(private productService: ProductService, private stockService: StockService) {}

  ngOnInit(): void {
    this.productService.getAll().subscribe((p) => (this.products = p));
  }

  loadStock(): void {
    if (!this.selectedProductId) return;
    this.stockService.get(this.selectedProductId).subscribe({
      next: (s) => (this.stock = s),
      error: () => (this.stock = null)
    });
  }

  submit(): void {
    if (!this.selectedProductId) return;
    this.stockService.move(this.selectedProductId, this.movement).subscribe({
      next: (s) => {
        this.stock = s;
        this.message = 'Mouvement enregistre';
        this.movement = { type: 'IN', quantity: 1, reason: '' };
      },
      error: (err) => (this.message = err?.error?.detail || 'Erreur')
    });
  }
}