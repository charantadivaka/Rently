import '@angular/compiler';
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { firstValueFrom, Observable, of, throwError } from 'rxjs';
import { checkAuthAccess } from './auth.guard';
import { sanitizeReturnUrl } from '../../modules/auth/login/login.component';
import { ApiService } from '../services/api.service';

describe('authGuard & LoginComponent returnUrl', () => {
  it('allows immediate access when access token is valid', () => {
    const res = checkAuthAccess(
      {
        isLoggedIn: true,
        refreshTokenValue: null,
        refreshToken: () => throwError(() => new Error('unused')),
        clearSession: () => {}
      },
      { createUrlTree: (commands, extras) => ({ commands, extras }) as any },
      '/profile'
    );

    assert.equal(res, true);
  });

  it('refreshes expired access token when refreshTokenValue exists', async () => {
    let refreshed = false;
    const res = checkAuthAccess(
      {
        isLoggedIn: false,
        refreshTokenValue: 'valid-refresh',
        refreshToken: () => {
          refreshed = true;
          return of({} as any);
        },
        clearSession: () => {
          assert.fail('clearSession should not be called on successful refresh');
        }
      },
      { createUrlTree: (commands, extras) => ({ commands, extras }) as any },
      '/bookings/12/inspect'
    );

    assert.equal(await firstValueFrom(res as Observable<boolean>), true);
    assert.equal(refreshed, true);
  });

  it('clears session and redirects to /auth/login with returnUrl when refresh fails', async () => {
    let cleared = false;
    const res = checkAuthAccess(
      {
        isLoggedIn: false,
        refreshTokenValue: 'expired-refresh',
        refreshToken: () => throwError(() => new Error('401')),
        clearSession: () => {
          cleared = true;
        }
      },
      { createUrlTree: (commands, extras) => ({ commands, extras }) as any },
      '/kyc'
    );

    const tree = (await firstValueFrom(res as Observable<any>)) as any;
    assert.equal(cleared, true);
    assert.deepEqual(tree.commands, ['/auth/login']);
    assert.deepEqual(tree.extras.queryParams, { returnUrl: '/kyc' });
  });

  it('sanitizeReturnUrl preserves internal paths and rejects open redirects', () => {
    assert.equal(sanitizeReturnUrl('/bookings/9/inspect?type=PRE'), '/bookings/9/inspect?type=PRE');
    assert.equal(sanitizeReturnUrl('https://evil.com/steal'), '/dashboard');
    assert.equal(sanitizeReturnUrl('//evil.com'), '/dashboard');
    assert.equal(sanitizeReturnUrl('/auth/login'), '/dashboard');
    assert.equal(sanitizeReturnUrl(null), '/dashboard');
  });
});

describe('ApiService profile & KYC endpoints', () => {
  it('calls /auth/me, /kyc/my, and fetches KYC document blob with normalized URL', () => {
    const getCalls: Array<{ url: string; options: any }> = [];
    const mockHttp = {
      get: (url: string, options?: any) => {
        getCalls.push({ url, options });
        return of({});
      }
    };
    const api = new ApiService(mockHttp as any);

    api.getMe();
    api.getMyKyc();
    api.getKycFile('/api/v1/kyc/files/7/aadhaar_123.jpg');

    assert.equal(getCalls[0].url, '/api/v1/auth/me');
    assert.equal(getCalls[1].url, '/api/v1/kyc/my');
    assert.equal(getCalls[2].url, '/api/v1/kyc/files/7/aadhaar_123.jpg');
    assert.deepEqual(getCalls[2].options, { responseType: 'blob' });
  });
});
