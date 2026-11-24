import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Order, OrderStatus } from '../models/order.model';

@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly url = `${environment.apiUrl}/orders`;
  constructor(private http: HttpClient) {}
  getAll(): Observable<Order[]> {
    return this.http.get<Order[]>(this.url);
  }
  getById(id: number): Observable<Order> {
    return this.http.get<Order>(`${this.url}/${id}`);
  }
  create(payload: any): Observable<Order> {
    return this.http.post<Order>(this.url, payload);
  }
  updateStatus(id: number, status: OrderStatus): Observable<Order> {
    return this.http.patch<Order>(`${this.url}/${id}/status`, null, { params: { status } });
  }
  cancel(id: number): Observable<Order> {
    return this.http.patch<Order>(`${this.url}/${id}/cancel`, null);
  }
}