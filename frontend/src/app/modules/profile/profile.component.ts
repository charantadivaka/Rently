import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../core/services/auth.service';
import { ApiService } from '../../core/services/api.service';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="container profile-container page-transition">
      <div class="card p-4 mx-auto max-w-2xl">
        <div class="profile-header flex-between align-center mb-4">
          <div class="flex align-center gap-3">
            <div class="user-avatar-lg">
              {{ user?.name?.[0]?.toUpperCase() }}
            </div>
            <div>
              <h2 class="mb-0">{{ user?.name }}</h2>
              <p class="text-secondary mb-0">{{ user?.role }}</p>
            </div>
          </div>
          
          <div class="wallet-badge" *ngIf="user?.walletBalance !== undefined">
            <span class="wallet-icon">💰</span>
            <span class="wallet-amount">₹{{ user?.walletBalance }}</span>
          </div>
        </div>

        <hr class="my-4" />

        <div class="info-grid">
          <div class="info-item">
            <span class="label">Email</span>
            <span class="value">{{ user?.email }}</span>
          </div>
          <div class="info-item">
            <span class="label">Phone</span>
            <span class="value">{{ user?.phone || 'Not provided' }}</span>
          </div>
          
          <div class="info-item kyc-status">
            <span class="label">Aadhaar Status</span>
            <span class="badge" [class.success]="user?.aadhaarVerified" [class.warning]="!user?.aadhaarVerified">
              {{ user?.aadhaarVerified ? 'Verified' : 'Pending' }}
            </span>
          </div>
          <div class="info-item kyc-status">
            <span class="label">Driving License Status</span>
            <span class="badge" [class.success]="user?.dlVerified" [class.warning]="!user?.dlVerified">
              {{ user?.dlVerified ? 'Verified' : 'Pending' }}
            </span>
          </div>
        </div>

        <div class="mt-5 text-center" *ngIf="!user?.aadhaarVerified || !user?.dlVerified">
          <p class="text-warning mb-3">Your KYC is incomplete. You cannot list or rent vehicles until verified.</p>
          <a routerLink="/kyc" class="btn btn-primary">Complete KYC Now</a>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .profile-container { padding: 40px 15px; }
    .max-w-2xl { max-width: 650px; }
    
    .user-avatar-lg {
      width: 70px; height: 70px;
      border-radius: 50%;
      background: linear-gradient(135deg, var(--primary), var(--accent));
      display: flex; align-items: center; justify-content: center;
      font-weight: 700; font-size: 2rem; color: #fff;
    }
    
    .wallet-badge {
      background: rgba(46, 204, 113, 0.15);
      border: 1px solid rgba(46, 204, 113, 0.3);
      padding: 8px 16px;
      border-radius: 20px;
      display: flex; align-items: center; gap: 8px;
    }
    .wallet-amount { font-weight: 700; color: #2ecc71; font-size: 1.1rem; }
    
    .info-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 20px;
    }
    .info-item {
      background: var(--bg-body);
      padding: 15px;
      border-radius: 12px;
      border: 1px solid var(--glass-border);
    }
    .info-item .label {
      display: block;
      font-size: 0.8rem;
      color: var(--text-secondary);
      margin-bottom: 5px;
      text-transform: uppercase;
      letter-spacing: 0.5px;
    }
    .info-item .value { font-size: 1.05rem; font-weight: 500; }
    
    .badge {
      display: inline-block;
      padding: 4px 10px;
      border-radius: 12px;
      font-size: 0.8rem;
      font-weight: 600;
    }
    .success { background: rgba(46, 204, 113, 0.2); color: #2ecc71; }
    .warning { background: rgba(241, 196, 15, 0.2); color: #f1c40f; }
    .text-warning { color: #f1c40f; }

    .my-4 { margin: 2rem 0; border-top: 1px solid var(--glass-border); border-bottom: none; }
    .mb-0 { margin-bottom: 0; }
    .mb-3 { margin-bottom: 1rem; }
    .mb-4 { margin-bottom: 1.5rem; }
    .mt-5 { margin-top: 2rem; }
    .align-center { align-items: center; }
    
    @media (max-width: 600px) {
      .info-grid { grid-template-columns: 1fr; }
      .profile-header { flex-direction: column; gap: 20px; text-align: center; }
      .flex.align-center.gap-3 { flex-direction: column; }
    }
  `]
})
export class ProfileComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);
  private readonly api = inject(ApiService);
  auth = inject(AuthService);
  user = this.auth.currentUser;

  ngOnInit(): void {
    this.api.getMe()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: profile => {
          this.user = profile;
          this.auth.syncCurrentUser(profile);
        },
        error: () => {}
      });
  }
}
