import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { of } from 'rxjs';
import { AuthService } from './auth.service';

function createMemoryStorage(): Storage {
  const store = new Map<string, string>();
  return {
    get length() { return store.size; },
    clear: () => store.clear(),
    getItem: (k: string) => store.get(k) ?? null,
    key: (i: number) => Array.from(store.keys())[i] ?? null,
    removeItem: (k: string) => { store.delete(k); },
    setItem: (k: string, v: string) => { store.set(k, String(v)); }
  };
}

function makeJwt(expOffsetSeconds: number): string {
  const header = Buffer.from(JSON.stringify({ alg: 'HS256' })).toString('base64url');
  const payload = Buffer.from(JSON.stringify({
    sub: 'user@test.com',
    exp: Math.floor(Date.now() / 1000) + expOffsetSeconds
  })).toString('base64url');
  return `${header}.${payload}.sig`;
}

describe('AuthService', () => {
  let storage: Storage;
  let postCalls: Array<{ url: string; body: unknown }>;
  let navigatedTo: unknown[][];
  let wsDisconnected: boolean;
  let authService: AuthService;

  beforeEach(() => {
    storage = createMemoryStorage();
    (globalThis as any).localStorage = storage;
    postCalls = [];
    navigatedTo = [];
    wsDisconnected = false;

    const mockHttp = {
      post: (url: string, body: unknown) => {
        postCalls.push({ url, body });
        return of({
          accessToken: makeJwt(3600),
          refreshToken: 'new-refresh-token',
          tokenType: 'Bearer',
          expiresIn: 3600,
          user: { id: 1, name: 'Riya', email: 'riya@test.com', role: 'RENTER', aadhaarVerified: true, dlVerified: true }
        });
      }
    };
    const mockRouter = {
      navigate: (commands: unknown[]) => {
        navigatedTo.push(commands);
        return Promise.resolve(true);
      }
    };
    const mockWs = {
      disconnect: () => {
        wsDisconnected = true;
      }
    };

    authService = new AuthService(mockHttp as any, mockRouter as any, mockWs as any);
  });

  it('safely handles corrupt JSON in rently_user without crashing', () => {
    storage.setItem('rently_user', '{bad-json');
    const svc = new AuthService({} as any, {} as any, { disconnect() {} } as any);
    assert.equal(svc.currentUser, null);
    assert.equal(storage.getItem('rently_user'), null);
  });

  it('evaluates isLoggedIn based on JWT expiration', () => {
    assert.equal(authService.isLoggedIn, false);

    storage.setItem('rently_token', makeJwt(-60));
    assert.equal(authService.isLoggedIn, false);

    storage.setItem('rently_token', makeJwt(600));
    assert.equal(authService.isLoggedIn, true);
  });

  it('refreshToken posts stored refresh token and updates auth state', async () => {
    await assert.rejects(
      () => new Promise((_, reject) => authService.refreshToken().subscribe({ error: reject })),
      /No refresh token/
    );

    storage.setItem('rently_refresh_token', 'old-refresh-token');
    await new Promise<void>((resolve, reject) => {
      authService.refreshToken().subscribe({
        next: () => resolve(),
        error: reject
      });
    });

    assert.equal(postCalls.length, 1);
    assert.equal(postCalls[0].url.endsWith('/auth/refresh'), true);
    assert.deepEqual(postCalls[0].body, { refreshToken: 'old-refresh-token' });
    assert.equal(storage.getItem('rently_refresh_token'), 'new-refresh-token');
    assert.equal(authService.currentUser?.email, 'riya@test.com');
  });

  it('logout disconnects WebSocket, clears storage, calls /auth/logout, and redirects to login', () => {
    storage.setItem('rently_token', 'tok');
    storage.setItem('rently_refresh_token', 'ref');
    storage.setItem('rently_user', JSON.stringify({ id: 1 }));

    authService.logout();

    assert.equal(wsDisconnected, true);
    assert.equal(postCalls.some(c => c.url.endsWith('/auth/logout')), true);
    assert.equal(storage.getItem('rently_token'), null);
    assert.equal(storage.getItem('rently_refresh_token'), null);
    assert.equal(storage.getItem('rently_user'), null);
    assert.equal(authService.currentUser, null);
    assert.deepEqual(navigatedTo, [['/auth/login']]);
  });

  it('syncCurrentUser updates localStorage and currentUser$ without navigation', () => {
    const updatedUser = {
      id: 1,
      name: 'Riya Updated',
      email: 'riya@test.com',
      role: 'OWNER' as const,
      aadhaarVerified: true,
      dlVerified: false,
      walletBalance: 1250
    };

    authService.syncCurrentUser(updatedUser);

    assert.equal(authService.currentUser?.walletBalance, 1250);
    assert.equal(JSON.parse(storage.getItem('rently_user')!).name, 'Riya Updated');
    assert.equal(navigatedTo.length, 0);
  });
});
