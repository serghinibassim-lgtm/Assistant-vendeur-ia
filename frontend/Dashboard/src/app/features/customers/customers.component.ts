import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Customer } from '../../core/models/customer.model';
import { CustomerService } from '../../core/services/customer.service';

@Component({
  selector: 'app-customers',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './customers.component.html'
})
export class CustomersComponent implements OnInit {
  customers: Customer[] = [];
  form: Omit<Customer, 'id'> = this.emptyForm();
  editingId: number | null = null;

  constructor(private service: CustomerService) {}
  ngOnInit(): void { this.load(); }
  load(): void { this.service.getAll().subscribe((c) => (this.customers = c)); }

  submit(): void {
    if (this.editingId) {
      this.service.update(this.editingId, this.form).subscribe(() => { this.reset(); this.load(); });
    } else {
      this.service.create(this.form).subscribe(() => { this.reset(); this.load(); });
    }
  }
  edit(c: Customer): void {
    this.editingId = c.id;
    this.form = {
      fullName: c.fullName,
      telegramChatId: c.telegramChatId,
      telegramUsername: c.telegramUsername,
      phoneNumber: c.phoneNumber
    };
  }
  remove(id: number): void { this.service.delete(id).subscribe(() => this.load()); }
  reset(): void { this.editingId = null; this.form = this.emptyForm(); }

  private emptyForm(): Omit<Customer, 'id'> {
    return { fullName: '', telegramChatId: null, telegramUsername: null, phoneNumber: null };
  }
}
