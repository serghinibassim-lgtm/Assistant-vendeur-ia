import { Injectable, computed, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap, timeout } from 'rxjs';
import { environment } from '../../../environments/environment';
import { LoginRequest, LoginResponse, RegisterRequest, User } from '../models/auth.model';

const LOGIN_TIMEOUT_MS = 15000;

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly tokenKey = 'access_token';

  private readonly tokenState = signal<string | null>(this.readValidToken());
  private readonly currentUserState = signal<User | null>(null);

  readonly token = this.tokenState.asReadonly();
  readonly currentUser = this.currentUserState.asReadonly();
  readonly isAuthenticated = computed(() => this.tokenState() !== null);

  constructor(private http: HttpClient, private router: Router) {}

  login(payload: LoginRequest): Observable<LoginResponse> {
    return this.http
      .post<LoginResponse>(`${environment.apiUrl}/api/auth/login`, payload)
      .pipe(
        timeout(LOGIN_TIMEOUT_MS),
        tap((res) => {
          localStorage.setItem(this.tokenKey, res.token);
          this.tokenState.set(res.token);
        })
      );
  }

  register(payload: RegisterRequest): Observable<User> {
    return this.http.post<User>(`${environment.apiUrl}/api/auth/register`, payload);
  }

  me(): Observable<User> {
    return this.http
      .get<User>(`${environment.apiUrl}/api/auth/me`)
      .pipe(tap((user) => this.currentUserState.set(user)));
  }

  logout(): void {
    this.clearSession();
    this.router.navigate(['/login']);
  }

  /**
   * Efface la session locale sans naviguer (utilise par l'intercepteur 401).
   */
  clearSession(): void {
    localStorage.removeItem(this.tokenKey);
    this.currentUserState.set(null);
    this.tokenState.set(null);
  }

  getToken(): string | null {
    return this.tokenState();
  }

  hasToken(): boolean {
    return this.tokenState() !== null;
  }

  private readValidToken(): string | null {
    const token = localStorage.getItem(this.tokenKey);
    if (!token || this.isTokenExpired(token)) {
      localStorage.removeItem(this.tokenKey);
      return null;
    }
    return token;
  }

  /**
   * Verifie la date d'expiration (`exp`) du JWT sans dependance externe.
   */
  private isTokenExpired(token: string): boolean {
    const parts = token.split('.');
    if (parts.length < 2) {
      return true;
    }
    try {
      const payload = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const padded = payload.padEnd(Math.ceil(payload.length / 4) * 4, '=');
      const decoded = JSON.parse(atob(padded)) as { exp?: number };
      return typeof decoded.exp !== 'number' || decoded.exp * 1000 <= Date.now();
    } catch {
      return true;
    }
  }
}
