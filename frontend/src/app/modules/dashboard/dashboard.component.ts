import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../core/services/auth.service';
import { ApiService } from '../../core/services/api.service';
import { Booking, User } from '../../core/models/models';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="dashboard">
      <div class="container">
        <!-- Welcome Header -->
        <div class="welcome-section animate-fade-up">
          <div>
            <h1>Welcome back, {{ user?.name ? user!.name.split(' ')[0] : 'User' }}! 👋</h1>
            <p class="subtitle">{{ greeting }}</p>
          </div>
          <div class="header-actions">
            <a routerLink="/vehicles" class="btn btn-primary">🔍 Find a Ride</a>
            <a *ngIf="isOwner" routerLink="/owner/list-vehicle" class="btn btn-ghost">+ List Vehicle</a>
          </div>
        </div>

        <!-- Stats Row -->
        <div class="stats-row">
          <div class="stat-card card">
            <div class="stat-icon">🏍️</div>
            <div class="stat-value">{{ totalRentals }}</div>
            <div class="stat-label">Total Rentals</div>
          </div>
          <div class="stat-card card" *ngIf="isOwner">
            <div class="stat-icon">💰</div>
            <div class="stat-value">₹{{ walletBalance | number:'1.0-0' }}</div>
            <div class="stat-label">Wallet Balance</div>
          </div>
          <div class="stat-card card">
            <div class="stat-icon">⭐</div>
            <div class="stat-value">{{ user?.avgRating || '—' }}</div>
            <div class="stat-label">Your Rating</div>
          </div>
          <div class="stat-card card">
            <div class="stat-icon">✅</div>
            <div class="stat-value">{{ completedRides }}</div>
            <div class="stat-label">Completed</div>
          </div>
        </div>

        <!-- Quick Links -->
        <div class="quick-links">
          <h2>Quick Actions</h2>
          <div class="grid-4">
            <a routerLink="/bookings" class="quick-card card">
              <span>📋</span>
              <h4>My Rentals</h4>
              <p>View booking history</p>
            </a>
            <a routerLink="/chat" class="quick-card card">
              <span>💬</span>
              <h4>Messages</h4>
              <p>Chat with owners/renters</p>
            </a>
            <a *ngIf="isOwner" routerLink="/owner/bookings" class="quick-card card">
              <span>🔑</span>
              <h4>Manage Bookings</h4>
              <p>Confirm or reject rides</p>
            </a>
            <a routerLink="/disputes" class="quick-card card">
              <span>⚖️</span>
              <h4>Disputes</h4>
              <p>Track reported ride issues</p>
            </a>
            <a routerLink="/vehicles" class="quick-card card">
              <span>🗺️</span>
              <h4>Explore</h4>
              <p>Browse nearby vehicles</p>
            </a>
          </div>
        </div>

        <!-- Recent Bookings -->
        <div class="recent-section" *ngIf="recentBookings.length > 0">
          <div class="flex-between" style="margin-bottom:16px">
            <h2>Recent Bookings</h2>
            <a routerLink="/bookings" class="btn btn-ghost btn-sm">View All →</a>
          </div>

          <div class="bookings-list">
            <div *ngFor="let b of recentBookings" class="booking-row card">
              <div class="booking-vehicle">
                <img [src]="b.vehicle.primaryImageUrl || 'assets/default-vehicle.png'"
                     [alt]="b.vehicle.brand" />
                <div>
                  <h4>{{ b.vehicle.brand }} {{ b.vehicle.model }}</h4>
                  <span class="booking-code-small">{{ b.bookingCode }}</span>
                </div>
              </div>
              <div class="booking-dates">
                <span>{{ b.startTime | date:'MMM d, ha' }}</span>
                <span class="arrow">→</span>
                <span>{{ b.endTime | date:'MMM d, ha' }}</span>
              </div>
              <div class="booking-amount">₹{{ b.totalAmount | number:'1.0-0' }}</div>
              <span class="badge" [ngClass]="'badge-' + b.status.toLowerCase()">{{ b.status }}</span>
              <a [routerLink]="['/bookings', b.id, 'ride']" *ngIf="b.status === 'ACTIVE'"
                 class="btn btn-accent btn-sm">🟢 View Ride</a>
            </div>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .dashboard { padding: 40px 0 80px; }

    .welcome-section {
      display: flex; align-items: center; justify-content: space-between;
      margin-bottom: 36px; flex-wrap: wrap; gap: 20px;
    }
    .welcome-section h1 { font-size: clamp(1.5rem, 4vw, 2.2rem); }
    .subtitle { color: var(--text-secondary); margin-top: 4px; }
    .header-actions { display: flex; gap: 12px; }

    .stats-row {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
      gap: 20px; margin-bottom: 40px;
    }
    .stat-card {
      text-align: center; padding: 28px 20px;
      display: flex; flex-direction: column; align-items: center; gap: 8px;
    }
    .stat-icon { font-size: 2rem; }
    .stat-value { font-size: 1.8rem; font-weight: 800; color: var(--primary-light); }
    .stat-label { font-size: 0.8rem; color: var(--text-secondary); }

    .quick-links { margin-bottom: 40px; }
    .quick-links h2 { margin-bottom: 20px; }
    .quick-card {
      display: flex; flex-direction: column; align-items: center;
      text-align: center; gap: 10px; padding: 28px 20px;
      text-decoration: none; color: var(--text-primary);
    }
    .quick-card span { font-size: 2rem; }
    .quick-card h4 { font-size: 1rem; }
    .quick-card p { font-size: 0.8rem; color: var(--text-secondary); }

    .recent-section h2 { font-size: 1.3rem; }
    .bookings-list { display: flex; flex-direction: column; gap: 12px; }

    .booking-row {
      display: flex; align-items: center; gap: 20px;
      flex-wrap: wrap; padding: 16px 20px;
    }
    .booking-vehicle { display: flex; align-items: center; gap: 14px; flex: 1; min-width: 200px; }
    .booking-vehicle img { width: 60px; height: 45px; object-fit: cover; border-radius: var(--radius-sm); }
    .booking-vehicle h4 { font-size: 0.95rem; }
    .booking-code-small { font-size: 0.75rem; color: var(--primary-light); }

    .booking-dates { display: flex; align-items: center; gap: 8px; font-size: 0.85rem; color: var(--text-secondary); }
    .arrow { color: var(--text-muted); }
    .booking-amount { font-weight: 700; color: var(--success); }
  `]
})
export class DashboardComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);
  user: User | null = null;
  recentBookings: Booking[] = [];
  totalRentals = 0;
  completedRides = 0;
  walletBalance = 0;

  get isOwner(): boolean { return ['OWNER', 'BOTH', 'ADMIN'].includes(this.user?.role ?? ''); }

  get greeting(): string {
    const h = new Date().getHours();
    if (h < 12) return 'Good morning! Ready for an adventure?';
    if (h < 17) return 'Good afternoon! Explore a new ride today.';
    return 'Good evening! Plan your next trip.';
  }

  constructor(private auth: AuthService, private api: ApiService) {}

  ngOnInit(): void {
    this.user = this.auth.currentUser;
    this.walletBalance = this.user?.walletBalance ?? 0;

    this.api.getMe()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: profile => {
          this.user = profile;
          this.walletBalance = profile.walletBalance ?? 0;
          this.auth.syncCurrentUser(profile);
        },
        error: () => {}
      });

    this.api.getMyRentals(0, 5)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: page => {
          this.recentBookings = page.content;
          this.totalRentals = page.totalElements;
          this.completedRides = page.content.filter(b => b.status === 'COMPLETED').length;
        },
        error: () => {
          this.recentBookings = [];
        }
      });
  }
}
