import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

export function sanitizeReturnUrl(returnUrl: string | null | undefined): string {
  if (
    returnUrl &&
    returnUrl.startsWith('/') &&
    !returnUrl.startsWith('//') &&
    !returnUrl.startsWith('/auth/')
  ) {
    return returnUrl;
  }
  return '/dashboard';
}

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="auth-page">
      <div class="auth-bg">
        <div class="bg-orb orb-1"></div>
        <div class="bg-orb orb-2"></div>
      </div>

      <div class="auth-card card-glass animate-fade-up">
        <div class="auth-logo">
          <span>🏍️</span>
          <h1>Rently</h1>
          <p>Welcome back! Sign in to continue.</p>
        </div>

        <form (ngSubmit)="login()" #loginForm="ngForm">
          <div class="form-group">
            <label class="form-label" for="email">Email Address</label>
            <input
              id="email" type="email" class="form-input"
              placeholder="you@example.com"
              [(ngModel)]="email" name="email"
              required email />
          </div>

          <div class="form-group">
            <label class="form-label" for="password">Password</label>
            <input
              id="password" type="password" class="form-input"
              placeholder="••••••••"
              [(ngModel)]="password" name="password"
              required minlength="8" />
          </div>

          <div *ngIf="error" class="alert-error">{{ error }}</div>

          <button type="submit" class="btn btn-primary" style="width:100%"
                  [disabled]="loading || loginForm.invalid">
            <span *ngIf="loading" class="spinner-sm"></span>
            {{ loading ? 'Signing in...' : 'Sign In 🚀' }}
          </button>
        </form>

        <p class="auth-footer">
          Don't have an account?
          <a routerLink="/auth/register">Register here</a>
        </p>
      </div>
    </div>
  `,
  styles: [`
    .auth-page {
      min-height: 100vh;
      display: flex; align-items: center; justify-content: center;
      position: relative; overflow: hidden;
      padding: 24px;
    }

    .auth-bg { position: absolute; inset: 0; z-index: 0; }
    .bg-orb {
      position: absolute; border-radius: 50%;
      filter: blur(80px); opacity: 0.15;
    }
    .orb-1 {
      width: 500px; height: 500px;
      background: var(--primary);
      top: -150px; left: -150px;
    }
    .orb-2 {
      width: 400px; height: 400px;
      background: var(--accent);
      bottom: -100px; right: -100px;
    }

    .auth-card {
      position: relative; z-index: 1;
      width: 100%; max-width: 440px;
      padding: 40px;
    }

    .auth-logo {
      text-align: center; margin-bottom: 32px;
    }
    .auth-logo span { font-size: 3rem; }
    .auth-logo h1 {
      font-size: 2rem; margin: 8px 0 4px;
      background: linear-gradient(135deg, var(--primary-light), var(--accent));
      -webkit-background-clip: text; -webkit-text-fill-color: transparent;
    }
    .auth-logo p { color: var(--text-secondary); font-size: 0.9rem; }

    .alert-error {
      background: rgba(231, 76, 60, 0.1);
      border: 1px solid rgba(231, 76, 60, 0.3);
      color: var(--danger);
      border-radius: var(--radius-sm);
      padding: 10px 14px;
      font-size: 0.875rem;
      margin-bottom: 16px;
    }

    .spinner-sm {
      width: 16px; height: 16px;
      border: 2px solid rgba(255,255,255,0.3);
      border-top-color: #fff;
      border-radius: 50%;
      animation: spin 0.8s linear infinite;
    }

    .auth-footer {
      text-align: center;
      margin-top: 24px;
      color: var(--text-secondary);
      font-size: 0.875rem;
    }
  `]
})
export class LoginComponent {
  email = '';
  password = '';
  loading = false;
  error = '';

  constructor(
    private auth: AuthService,
    private router: Router,
    private route: ActivatedRoute
  ) {}

  login(): void {
    this.loading = true;
    this.error = '';

    const returnUrl = sanitizeReturnUrl(this.route.snapshot.queryParamMap.get('returnUrl'));

    this.auth.login(this.email, this.password).subscribe({
      next: () => this.router.navigateByUrl(returnUrl),
      error: (err: any) => {
        this.loading = false;
        this.error = err?.error?.message || 'Invalid email or password';
      }
    });
  }
}
