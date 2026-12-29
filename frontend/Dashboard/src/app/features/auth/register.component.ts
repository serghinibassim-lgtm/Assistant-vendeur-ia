import { Component, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-register',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './register.component.html'
})
export class RegisterComponent {
  firstname = '';
  lastname = '';
  email = '';
  password = '';
  confirmPassword = '';
  readonly loading = signal(false);
  readonly error = signal('');

  constructor(private auth: AuthService, private router: Router) {}

  submit(): void {
    if (this.loading()) {
      return;
    }
    this.error.set('');

    if (!this.firstname.trim() || !this.lastname.trim() || !this.email.trim()) {
      this.error.set('Veuillez remplir tous les champs.');
      return;
    }
    if (this.password.length < 8) {
      this.error.set('Le mot de passe doit contenir au moins 8 caractères.');
      return;
    }
    if (this.password !== this.confirmPassword) {
      this.error.set('Les mots de passe ne correspondent pas.');
      return;
    }

    this.loading.set(true);
    this.auth
      .register({
        firstname: this.firstname.trim(),
        lastname: this.lastname.trim(),
        email: this.email.trim(),
        password: this.password
      })
      .subscribe({
        next: () => {
          this.loading.set(false);
          void this.router.navigate(['/login'], { queryParams: { registered: '1' } });
        },
        error: (err: HttpErrorResponse) => {
          this.loading.set(false);
          if (err.status === 409) {
            this.error.set('Cet email est déjà utilisé.');
          } else if (err.status === 400) {
            this.error.set(err.error?.detail ?? 'Données invalides. Vérifiez le formulaire.');
          } else {
            this.error.set('Une erreur est survenue. Réessayez.');
          }
        }
      });
  }
}
