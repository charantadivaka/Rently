import { inject } from '@angular/core';
import { CanActivateFn, Router, UrlTree } from '@angular/router';
import { Observable, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';
import { AuthService } from '../services/auth.service';

export function checkAuthAccess(
  auth: Pick<AuthService, 'isLoggedIn' | 'refreshTokenValue' | 'refreshToken' | 'clearSession'>,
  router: Pick<Router, 'createUrlTree'>,
  returnUrl: string
): boolean | UrlTree | Observable<boolean | UrlTree> {
  if (auth.isLoggedIn) return true;

  if (auth.refreshTokenValue) {
    return auth.refreshToken().pipe(
      map(() => true),
      catchError(() => {
        auth.clearSession();
        return of(router.createUrlTree(['/auth/login'], { queryParams: { returnUrl } }));
      })
    );
  }

  return router.createUrlTree(['/auth/login'], { queryParams: { returnUrl } });
}

export const authGuard: CanActivateFn = (_route, state) => {
  return checkAuthAccess(inject(AuthService), inject(Router), state.url);
};

export const ownerGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.isOwner) return true;

  return router.createUrlTree(['/dashboard']);
};

export const adminGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.isAdmin) return true;

  return router.createUrlTree(['/dashboard']);
};

export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.isLoggedIn) {
    return router.createUrlTree(['/dashboard']);
  }

  if (auth.refreshTokenValue) {
    return auth.refreshToken().pipe(
      map(() => router.createUrlTree(['/dashboard'])),
      catchError(() => {
        auth.clearSession();
        return of(true);
      })
    );
  }

  return true;
};
