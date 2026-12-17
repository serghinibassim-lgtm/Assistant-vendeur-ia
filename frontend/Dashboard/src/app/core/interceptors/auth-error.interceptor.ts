import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';

/**
 * Redirige vers la page de connexion des qu'une requete protegee repond 401
 * (token expire, token revoque ou session absente).
 */
export const authErrorInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      const isLoginRequest = req.url.includes('/api/auth/login');
      if (error.status === 401 && !isLoginRequest) {
        auth.clearSession();
        if (!router.url.startsWith('/login')) {
          router.navigate(['/login'], { queryParams: { expired: '1' } });
        }
      }
      return throwError(() => error);
    })
  );
};
