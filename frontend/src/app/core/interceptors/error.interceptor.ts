import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, finalize, shareReplay, switchMap } from 'rxjs/operators';
import { Observable, throwError } from 'rxjs';
import { ToastService } from '../services/toast.service';
import { AuthService } from '../services/auth.service';
import { AuthResponse } from '../models/models';

const REFRESH_ATTEMPTED = new HttpContextToken<boolean>(() => false);
let refreshInFlight$: Observable<AuthResponse> | null = null;

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const toastService = inject(ToastService);
  const authService = inject(AuthService);

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        const isAuthEndpoint =
          req.url.includes('/auth/login') ||
          req.url.includes('/auth/register') ||
          req.url.includes('/auth/refresh');

        if (isAuthEndpoint) {
          if (req.url.includes('/auth/refresh')) {
            authService.logout();
            toastService.show('Session expired. Please login again.', 'error');
          } else {
            const msg = error.error?.message || 'Invalid credentials.';
            toastService.show(msg, 'error');
          }
          return throwError(() => error);
        }

        if (!req.context.get(REFRESH_ATTEMPTED) && authService.refreshTokenValue) {
          if (!refreshInFlight$) {
            refreshInFlight$ = authService.refreshToken().pipe(
              shareReplay(1),
              finalize(() => {
                refreshInFlight$ = null;
              })
            );
          }

          return refreshInFlight$.pipe(
            switchMap(res => {
              const retriedReq = req.clone({
                setHeaders: { Authorization: `Bearer ${res.accessToken}` },
                context: req.context.set(REFRESH_ATTEMPTED, true)
              });
              return next(retriedReq);
            }),
            catchError(refreshErr => {
              authService.logout();
              toastService.show('Session expired or unauthorized. Please login again.', 'error');
              return throwError(() => refreshErr);
            })
          );
        }

        authService.logout();
        toastService.show('Session expired or unauthorized. Please login again.', 'error');
        return throwError(() => error);
      }

      let errorMsg = 'An unexpected error occurred';
      const fieldErrors = error.error?.errors;
      if (typeof ErrorEvent !== 'undefined' && error.error instanceof ErrorEvent) {
        errorMsg = `Error: ${error.error.message}`;
      } else if (error.status === 403) {
        errorMsg = 'You do not have permission to perform this action.';
      } else if (fieldErrors && typeof fieldErrors === 'object' && !Array.isArray(fieldErrors)) {
        const entries = Object.entries(fieldErrors)
          .filter(([, msg]) => msg !== null && msg !== undefined && String(msg).trim().length > 0)
          .map(([field, msg]) => `${field}: ${msg}`);
        errorMsg = entries.length > 0
          ? entries.join(' | ')
          : (error.error?.message || 'Validation failed');
      } else if (error.error && error.error.message) {
        errorMsg = error.error.message;
      } else {
        errorMsg = `Server error (${error.status}): ${error.statusText}`;
      }

      toastService.show(errorMsg, 'error');
      return throwError(() => error);
    })
  );
};
