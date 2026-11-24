import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Category, CategoryRequest } from '../../core/models/category.model';
import { CategoryService } from '../../core/services/category.service';

@Component({
  selector: 'app-categories',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './categories.component.html'
})
export class CategoriesComponent implements OnInit {
  categories: Category[] = [];
  form: CategoryRequest = { name: '', description: '' };
  editingId: number | null = null;

  constructor(private service: CategoryService) {}

  ngOnInit(): void { this.load(); }
  load(): void { this.service.getAll().subscribe((c) => (this.categories = c)); }

  submit(): void {
    if (this.editingId) {
      this.service.update(this.editingId, this.form).subscribe(() => { this.reset(); this.load(); });
    } else {
      this.service.create(this.form).subscribe(() => { this.reset(); this.load(); });
    }
  }
  edit(c: Category): void { this.editingId = c.id; this.form = { name: c.name, description: c.description }; }
  remove(id: number): void { this.service.delete(id).subscribe(() => this.load()); }
  reset(): void { this.editingId = null; this.form = { name: '', description: '' }; }
}