import '@angular/compiler';
import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { Injector, runInInjectionContext } from '@angular/core';
import { HttpErrorResponse, HttpRequest, HttpResponse } from '@angular/common/http';
import { Observable, of, throwError } from 'rxjs';
import { errorInterceptor } from './error.interceptor';
import { AuthService } from '../services/auth.service';
import { ToastService } from '../services/toast.service';

describe('errorInterceptor', () => {
  let toasts: Array<{ message: string; type: string }>;
  let logoutCalls: number;
  let refreshCalls: number;
  let refreshResult$: () => Observable<any>;
  let storedRefreshToken: string | null;
  let injector: Injector;

  beforeEach(() => {
    toasts = [];
    logoutCalls = 0;
    refreshCalls = 0;
    storedRefreshToken = 'refresh-123';
    refreshResult$ = () => of({
      accessToken: 'fresh-access-token',
      refreshToken: 'refresh-456',
      tokenType: 'Bearer',
      expiresIn: 3600,
      user: { id: 1, name: 'Test', email: 'test@rently.com', role: 'RENTER', aadhaarVerified: true, dlVerified: true }
    });

    injector = Injector.create({
      providers: [
        {
          provide: ToastService,
          useValue: {
            show: (message: string, type = 'info') => toasts.push({ message, type })
          }
        },
        {
          provide: AuthService,
          useValue: {
            get refreshTokenValue() { return storedRefreshToken; },
            refreshToken: () => {
              refreshCalls++;
              return refreshResult$();
            },
            logout: () => {
              logoutCalls++;
            }
          }
        }
      ]
    });
  });

  function invoke(req: HttpRequest<unknown>, handler: (r: HttpRequest<unknown>) => Observable<any>): Promise<any> {
    return new Promise((resolve, reject) => {
      runInInjectionContext(injector, () => {
        errorInterceptor(req, handler as any).subscribe({ next: resolve, error: reject });
      });
    });
  }

  it('refreshes token once and retries failed 401 request with fresh Bearer header', async () => {
    const req = new HttpRequest('GET', '/api/v1/bookings/my-rentals');
    let attempts = 0;
    const seenHeaders: string[] = [];

    const res = await invoke(req, r => {
      attempts++;
      seenHeaders.push(r.headers.get('Authorization') ?? 'none');
      if (attempts === 1) {
        return throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' }));
      }
      return of(new HttpResponse({ status: 200, body: { ok: true } }));
    });

    assert.equal(refreshCalls, 1);
    assert.equal(logoutCalls, 0);
    assert.deepEqual(seenHeaders, ['none', 'Bearer fresh-access-token']);
    assert.deepEqual(res.body, { ok: true });
  });

  it('does not refresh or logout on 401 from /auth/login', async () => {
    const req = new HttpRequest('POST', '/api/v1/auth/login', {});

    await assert.rejects(() =>
      invoke(req, () => throwError(() => new HttpErrorResponse({
        status: 401,
        statusText: 'Unauthorized',
        error: { message: 'Invalid email or password' }
      })))
    );

    assert.equal(refreshCalls, 0);
    assert.equal(logoutCalls, 0);
    assert.equal(toasts[0].message, 'Invalid email or password');
  });

  it('logs out when refresh token call fails on 401', async () => {
    refreshResult$ = () => throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' }));
    const req = new HttpRequest('GET', '/api/v1/bookings/1');

    await assert.rejects(() =>
      invoke(req, () => throwError(() => new HttpErrorResponse({ status: 401, statusText: 'Unauthorized' })))
    );

    assert.equal(refreshCalls, 1);
    assert.equal(logoutCalls, 1);
    assert.equal(toasts.some(t => t.type === 'error'), true);
  });

  it('shows permission toast on 403 without logging out', async () => {
    const req = new HttpRequest('GET', '/api/v1/admin/stats');

    await assert.rejects(() =>
      invoke(req, () => throwError(() => new HttpErrorResponse({ status: 403, statusText: 'Forbidden' })))
    );

    assert.equal(logoutCalls, 0);
    assert.equal(toasts[0].message, 'You do not have permission to perform this action.');
  });

  it('formats Spring validation field errors into toast message', async () => {
    const req = new HttpRequest('POST', '/api/v1/auth/register', {});

    await assert.rejects(() =>
      invoke(req, () => throwError(() => new HttpErrorResponse({
        status: 400,
        statusText: 'Bad Request',
        error: {
          message: 'Validation failed',
          errors: { email: 'must be a well-formed email address', phone: 'is invalid' }
        }
      })))
    );

    assert.equal(toasts[0].type, 'error');
    assert.match(toasts[0].message, /email: must be a well-formed email address/);
    assert.match(toasts[0].message, /phone: is invalid/);
  });
});
