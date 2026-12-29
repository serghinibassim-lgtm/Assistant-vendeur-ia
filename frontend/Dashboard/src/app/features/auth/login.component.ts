import { Component, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './login.component.html'
})
export class LoginComponent {
  email = '';
  password = '';
  readonly loading = signal(false);
  readonly error = signal('');
  readonly registered: boolean;
  readonly sessionExpired: boolean;

  constructor(
    private auth: AuthService,
    private router: Router,
    route: ActivatedRoute
  ) {
    this.registered = route.snapshot.queryParamMap.get('registered') === '1';
    this.sessionExpired = route.snapshot.queryParamMap.get('expired') === '1';
  }

  submit(): void {
    if (this.loading()) {
      return;
    }
    const email = this.email.trim();
    if (!email || !this.password) {
      this.error.set('Veuillez saisir votre email et votre mot de passe.');
      return;
    }

    this.loading.set(true);
    this.error.set('');
    this.auth.login({ email, password: this.password }).subscribe({
      next: () => {
        this.loading.set(false);
        void this.router.navigateByUrl('/dashboard');
      },
      error: (err: HttpErrorResponse) => {
        this.loading.set(false);
        this.error.set(this.errorMessage(err));
      }
    });
  }

  private errorMessage(err: HttpErrorResponse): string {
    if (err.status === 400 || err.status === 401) {
      return 'Email ou mot de passe incorrect.';
    }
    if ((err as { name?: string }).name === 'TimeoutError') {
      return 'Le serveur met trop de temps à répondre. Réessayez.';
    }
    if (err.status === 0) {
      return 'Impossible de joindre le serveur. Vérifiez que le backend est démarré.';
    }
    return err.error?.detail || 'Une erreur est survenue. Réessayez.';
  }
}
