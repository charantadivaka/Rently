import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService } from '../../../core/services/api.service';
import { ToastService } from '../../../core/services/toast.service';
import { Booking } from '../../../core/models/models';

@Component({
  selector: 'app-owner-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="owner-dashboard">
      <div class="container">

        <div class="page-header animate-fade-up">
          <div>
            <h1>🏠 Owner Dashboard</h1>
            <p class="subtitle">Manage your vehicles and bookings</p>
          </div>
          <a routerLink="/owner/list-vehicle" class="btn btn-primary">+ List New Vehicle</a>
        </div>

        <!-- Stats -->
        <div class="stats-grid animate-fade-up">
          <div class="stat-card card" *ngFor="let s of stats">
            <div class="stat-icon">{{ s.icon }}</div>
            <div class="stat-value">{{ s.value }}</div>
            <div class="stat-label">{{ s.label }}</div>
          </div>
        </div>

        <!-- Quick Actions -->
        <div class="quick-section">
          <h2>Quick Actions</h2>
          <div class="quick-grid">
            <a routerLink="/owner/bookings" class="quick-card card">
              <span>📋</span>
              <h4>Manage Bookings</h4>
              <p>Confirm or reject pending requests</p>
            </a>
            <a routerLink="/owner/list-vehicle" class="quick-card card">
              <span>➕</span>
              <h4>Add Vehicle</h4>
              <p>List another vehicle for rent</p>
            </a>
            <a routerLink="/chat" class="quick-card card">
              <span>💬</span>
              <h4>Messages</h4>
              <p>Chat with renters privately</p>
            </a>
          </div>
        </div>

        <!-- Recent Bookings -->
        <div class="recent-section animate-fade-up">
          <div class="flex-between" style="margin-bottom: 20px;">
            <h2>Pending Approvals</h2>
            <a routerLink="/owner/bookings" class="btn btn-ghost btn-sm">View All →</a>
          </div>

          <div *ngIf="loading" class="loading-list">
            <div *ngFor="let i of [1,2]" class="skeleton-row card"></div>
          </div>

          <div *ngIf="!loading && pendingBookings.length > 0" class="bookings-list">
            <div *ngFor="let b of pendingBookings" class="booking-row card">
              <div class="booking-vehicle-info">
                <img [src]="b.vehicle.primaryImageUrl || 'assets/default-vehicle.png'"
                     [alt]="b.vehicle.brand" class="bv-img" />
                <div>
                  <h4>{{ b.vehicle.brand }} {{ b.vehicle.model }}</h4>
                  <span class="booking-code">{{ b.bookingCode }}</span>
                </div>
              </div>
              <div class="booking-dates">
                <span>{{ b.startTime | date:'MMM d, ha' }}</span>
                <span class="arrow">→</span>
                <span>{{ b.endTime | date:'MMM d, ha' }}</span>
              </div>
              <div class="booking-amt">₹{{ b.totalAmount | number:'1.0-0' }}</div>
              <span class="badge badge-pending">PENDING</span>
              <div class="action-btns">
                <button class="btn btn-primary btn-sm" (click)="confirm(b.id)">✅ Confirm</button>
                <button class="btn btn-ghost btn-sm danger-btn" (click)="reject(b.id)">✕ Reject</button>
              </div>
            </div>
          </div>

          <div *ngIf="!loading && pendingBookings.length === 0" class="empty-mini">
            <span>🎉</span>
            <p>No pending approvals!</p>
          </div>
        </div>

      </div>
    </div>
  `,
  styles: [`
    .owner-dashboard { padding: 40px 0 80px; min-height: 100vh; }

    .page-header {
      display: flex; justify-content: space-between; align-items: flex-start;
      margin-bottom: 36px; gap: 20px; flex-wrap: wrap;
    }
    .page-header h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin-bottom: 6px; }
    .subtitle { color: var(--text-secondary); }

    .stats-grid {
      display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
      gap: 20px; margin-bottom: 40px;
    }
    .stat-card { text-align: center; padding: 28px 20px; display: flex; flex-direction: column; align-items: center; gap: 8px; }
    .stat-icon { font-size: 2rem; }
    .stat-value { font-size: 1.8rem; font-weight: 800; color: var(--primary-light); }
    .stat-label { font-size: 0.8rem; color: var(--text-secondary); }

    .quick-section { margin-bottom: 40px; }
    .quick-section h2 { margin-bottom: 20px; }
    .quick-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 16px; }
    .quick-card {
      display: flex; flex-direction: column; align-items: center; text-align: center;
      gap: 8px; padding: 28px 20px; text-decoration: none; color: var(--text-primary);
    }
    .quick-card span { font-size: 2rem; }
    .quick-card h4 { font-size: 0.95rem; }
    .quick-card p { font-size: 0.8rem; color: var(--text-secondary); }

    .recent-section { margin-bottom: 40px; }
    .recent-section h2 { font-size: 1.2rem; }

    .loading-list { display: flex; flex-direction: column; gap: 12px; }
    .skeleton-row { height: 80px; animation: shimmer 1.5s infinite; }
    @keyframes shimmer {
      0% { background-color: var(--bg-card); }
      50% { background-color: var(--bg-elevated); }
      100% { background-color: var(--bg-card); }
    }

    .bookings-list { display: flex; flex-direction: column; gap: 12px; }
    .booking-row {
      display: flex; align-items: center; gap: 20px;
      flex-wrap: wrap; padding: 16px 20px;
    }
    .booking-vehicle-info { display: flex; align-items: center; gap: 12px; flex: 1; min-width: 200px; }
    .bv-img { width: 70px; height: 50px; object-fit: cover; border-radius: var(--radius-sm); }
    .booking-vehicle-info h4 { font-size: 0.95rem; margin-bottom: 2px; }
    .booking-code { font-size: 0.75rem; color: var(--primary-light); }
    .booking-dates { display: flex; align-items: center; gap: 6px; font-size: 0.85rem; color: var(--text-secondary); }
    .arrow { color: var(--text-muted); }
    .booking-amt { font-weight: 700; color: var(--success); }
    .action-btns { display: flex; gap: 8px; }
    .danger-btn:hover { color: var(--danger); border-color: var(--danger); }

    .empty-mini {
      text-align: center; padding: 48px; display: flex; flex-direction: column; align-items: center; gap: 8px;
    }
    .empty-mini span { font-size: 2.5rem; }
    .empty-mini p { color: var(--text-secondary); }
  `]
})
export class OwnerDashboardComponent implements OnInit {
  pendingBookings: Booking[] = [];
  loading = true;

  stats = [
    { icon: '🚗', value: '—', label: 'My Vehicles' },
    { icon: '📋', value: '—', label: 'Total Bookings' },
    { icon: '💰', value: '₹—', label: 'Total Earned' },
    { icon: '⭐', value: '—', label: 'Avg Rating' }
  ];

  constructor(private api: ApiService, private toast: ToastService) {}

  ngOnInit(): void {
    this.loadDashboard();
  }

  loadDashboard(): void {
    this.loading = true;
    forkJoin({
      analytics: this.api.getOwnerAnalytics(),
      listings: this.api.getMyListings(0, 10)
    }).subscribe({
      next: ({ analytics, listings }) => {
        this.stats[0].value = String(analytics.totalVehicles);
        this.stats[1].value = String(analytics.totalBookings);
        this.stats[2].value = '₹' + Number(analytics.totalRevenue ?? 0).toFixed(0);
        this.stats[3].value = analytics.averageRating > 0
          ? analytics.averageRating.toFixed(1)
          : 'New';
        this.pendingBookings = listings.content.filter(b => b.status === 'PENDING');
        this.loading = false;
      },
      error: () => {
        this.loading = false;
      }
    });
  }

  confirm(id: number): void {
    this.api.confirmBooking(id).subscribe({
      next: () => {
        this.toast.show('Booking confirmed.', 'success');
        this.loadDashboard();
      }
    });
  }

  reject(id: number): void {
    if (!confirm('Reject this booking?')) return;
    this.api.cancelBooking(id, 'Rejected by owner').subscribe({
      next: () => {
        this.toast.show('Booking rejected.', 'info');
        this.loadDashboard();
      }
    });
  }
}
