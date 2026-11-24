import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Product, ProductRequest } from '../../core/models/product.model';
import { Category } from '../../core/models/category.model';
import { ProductService } from '../../core/services/product.service';
import { CategoryService } from '../../core/services/category.service';

@Component({
  selector: 'app-products',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './products.component.html'
})
export class ProductsComponent implements OnInit {
  products: Product[] = [];
  categories: Category[] = [];
  form: ProductRequest = { sku: '', name: '', description: '', price: 0, categoryId: null, active: true };
  editingId: number | null = null;

  constructor(private productService: ProductService, private categoryService: CategoryService) {}

  ngOnInit(): void {
    this.load();
    this.categoryService.getAll().subscribe((c) => (this.categories = c));
  }

  load(): void {
    this.productService.getAll().subscribe((p) => (this.products = p));
  }

  submit(): void {
    if (this.editingId) {
      this.productService.update(this.editingId, this.form).subscribe(() => {
        this.reset();
        this.load();
      });
    } else {
      this.productService.create(this.form).subscribe(() => {
        this.reset();
        this.load();
      });
    }
  }

  edit(p: Product): void {
    this.editingId = p.id;
    this.form = {
      sku: p.sku,
      name: p.name,
      description: p.description,
      price: p.price,
      categoryId: p.categoryId,
      active: p.active
    };
  }

  remove(id: number): void {
    this.productService.delete(id).subscribe(() => this.load());
  }

  reset(): void {
    this.editingId = null;
    this.form = { sku: '', name: '', description: '', price: 0, categoryId: null, active: true };
  }
}