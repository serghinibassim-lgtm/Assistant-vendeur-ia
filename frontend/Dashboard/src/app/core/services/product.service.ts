import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Product, ProductRequest } from '../models/product.model';

@Injectable({ providedIn: 'root' })
export class ProductService {
  private readonly url = `${environment.apiUrl}/products`;
  constructor(private http: HttpClient) {}
  getAll(name?: string, categoryId?: number): Observable<Product[]> {
    const params: Record<string, string> = {};
    if (name) params['name'] = name;
    if (categoryId) params['categoryId'] = String(categoryId);
    return this.http.get<Product[]>(this.url, { params });
  }
  getById(id: number): Observable<Product> {
    return this.http.get<Product>(`${this.url}/${id}`);
  }
  create(payload: ProductRequest): Observable<Product> {
    return this.http.post<Product>(this.url, payload);
  }
  update(id: number, payload: ProductRequest): Observable<Product> {
    return this.http.put<Product>(`${this.url}/${id}`, payload);
  }
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}