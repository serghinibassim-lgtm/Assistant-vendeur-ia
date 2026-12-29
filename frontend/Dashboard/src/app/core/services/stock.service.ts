import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Stock, StockMovementRequest } from '../models/stock.model';

@Injectable({ providedIn: 'root' })
export class StockService {
  private readonly url = `${environment.apiUrl}/stock`;
  constructor(private http: HttpClient) {}
  get(productId: number): Observable<Stock> {
    return this.http.get<Stock>(`${this.url}/${productId}`);
  }
  getAll(): Observable<Stock[]> {
    return this.http.get<Stock[]>(this.url);
  }
  move(productId: number, payload: StockMovementRequest): Observable<Stock> {
    return this.http.post<Stock>(`${this.url}/${productId}/movements`, payload);
  }
  movements(productId: number): Observable<any[]> {
    return this.http.get<any[]>(`${this.url}/${productId}/movements`);
  }
}