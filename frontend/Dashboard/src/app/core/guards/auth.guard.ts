import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { AuthService } from '../services/auth.service';

export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const hadToken = !!auth.getToken();
  if (auth.hasToken()) {
    return true;
  }
  router.navigate(['/login'], { queryParams: hadToken ? { expired: '1' } : {} });
  return false;
};