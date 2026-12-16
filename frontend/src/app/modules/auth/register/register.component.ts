import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-register',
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
          <h1>Join Rently</h1>
          <p>Start earning or exploring today.</p>
        </div>

        <form (ngSubmit)="register()" #regForm="ngForm">
          <div class="form-group">
            <label class="form-label">Full Name</label>
            <input type="text" class="form-input" placeholder="Arun Kumar"
                   [(ngModel)]="form.name" name="name" required minlength="2" maxlength="100" />
          </div>

          <div class="form-group">
            <label class="form-label">Email Address</label>
            <input type="email" class="form-input" placeholder="you@example.com"
                   [(ngModel)]="form.email" name="email" required email maxlength="150" />
          </div>

          <div class="form-group">
            <label class="form-label">Phone Number</label>
            <input type="tel" class="form-input" placeholder="+91 9876543210"
                   [(ngModel)]="form.phone" name="phone" required minlength="8" maxlength="20" />
          </div>

          <div class="form-group">
            <label class="form-label">Password</label>
            <input type="password" class="form-input" placeholder="Min 8 characters"
                   [(ngModel)]="form.password" name="password" required minlength="8" maxlength="100" />
          </div>

          <div class="form-group">
            <label class="form-label">I want to</label>
            <div class="role-selector">
              <label *ngFor="let r of roles" class="role-option"
                     [class.selected]="form.role === r.value">
                <input type="radio" [(ngModel)]="form.role" [value]="r.value" name="role" />
                <span class="role-icon">{{ r.icon }}</span>
                <span>{{ r.label }}</span>
              </label>
            </div>
          </div>

          <div *ngIf="error" class="alert-error">{{ error }}</div>

          <button type="submit" class="btn btn-primary" style="width:100%"
                  [disabled]="loading || regForm.invalid">
            {{ loading ? 'Creating account...' : 'Create Account 🎉' }}
          </button>
        </form>

        <p class="auth-footer">
          Already have an account? <a routerLink="/auth/login">Sign in</a>
        </p>
      </div>
    </div>
  `,
  styles: [`
    .auth-page {
      min-height: 100vh; display: flex; align-items: center;
      justify-content: center; position: relative; overflow: hidden; padding: 24px;
    }
    .auth-bg { position: absolute; inset: 0; z-index: 0; }
    .bg-orb { position: absolute; border-radius: 50%; filter: blur(80px); opacity: 0.15; }
    .orb-1 { width: 500px; height: 500px; background: var(--primary); top: -100px; right: -150px; }
    .orb-2 { width: 400px; height: 400px; background: var(--accent); bottom: -100px; left: -100px; }

    .auth-card { position: relative; z-index: 1; width: 100%; max-width: 480px; padding: 40px; }
    .auth-logo { text-align: center; margin-bottom: 28px; }
    .auth-logo span { font-size: 2.5rem; }
    .auth-logo h1 {
      font-size: 1.8rem; margin: 8px 0 4px;
      background: linear-gradient(135deg, var(--primary-light), var(--accent));
      -webkit-background-clip: text; -webkit-text-fill-color: transparent;
    }
    .auth-logo p { color: var(--text-secondary); font-size: 0.875rem; }

    .role-selector { display: flex; gap: 10px; }
    .role-option {
      flex: 1; display: flex; flex-direction: column; align-items: center; gap: 6px;
      padding: 14px 10px; border-radius: var(--radius-md); cursor: pointer;
      border: 1px solid var(--glass-border); background: var(--bg-elevated);
      transition: all var(--transition); font-size: 0.8rem; color: var(--text-secondary);
    }
    .role-option.selected {
      border-color: var(--primary); background: rgba(108,99,255,0.1); color: var(--primary-light);
    }
    .role-option input[type=radio] { display: none; }
    .role-icon { font-size: 1.4rem; }

    .alert-error {
      background: rgba(231,76,60,0.1); border: 1px solid rgba(231,76,60,0.3);
      color: var(--danger); border-radius: var(--radius-sm); padding: 10px 14px;
      font-size: 0.875rem; margin-bottom: 16px;
    }
    .auth-footer { text-align: center; margin-top: 20px; color: var(--text-secondary); font-size: 0.875rem; }
  `]
})
export class RegisterComponent {
  form = { name: '', email: '', phone: '', password: '', role: 'RENTER' };
  loading = false;
  error = '';

  roles = [
    { value: 'RENTER', label: 'Rent Rides', icon: '🏍️' },
    { value: 'OWNER', label: 'List Vehicle', icon: '💰' },
    { value: 'BOTH', label: 'Both', icon: '⚡' }
  ];

  constructor(private auth: AuthService, private router: Router) {}

  register(): void {
    this.loading = true;
    this.error = '';

    this.auth.register(this.form).subscribe({
      next: () => this.router.navigate(['/dashboard']),
      error: (err: any) => {
        this.loading = false;
        this.error = err?.error?.message || 'Registration failed. Please try again.';
      }
    });
  }
}
