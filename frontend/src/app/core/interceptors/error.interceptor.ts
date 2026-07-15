import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError } from 'rxjs/operators';
import { throwError } from 'rxjs';
import { ToastService } from '../services/toast.service';
import { AuthService } from '../services/auth.service';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const toastService = inject(ToastService);
  const authService = inject(AuthService);

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      let errorMsg = 'An unexpected error occurred';
      
      if (error.error instanceof ErrorEvent) {
        errorMsg = `Error: ${error.error.message}`;
      } else {
        if (error.status === 401) {
          errorMsg = 'Session expired or unauthorized. Please login again.';
          authService.logout();
        } else if (error.status === 403) {
          errorMsg = 'You do not have permission to perform this action.';
        } else if (error.error && error.error.message) {
          errorMsg = error.error.message;
        } else {
          errorMsg = `Server error (${error.status}): ${error.statusText}`;
        }
      }
      
      toastService.show(errorMsg, 'error');
      return throwError(() => error);
    })
  );
};
