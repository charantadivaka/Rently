import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of, Subscription } from 'rxjs';
import { ApiService } from '../../../core/services/api.service';
import { ToastService } from '../../../core/services/toast.service';
import { Booking, Vehicle } from '../../../core/models/models';

@Component({
  selector: 'app-owner-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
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

        <!-- My Vehicles Management -->
        <div class="recent-section animate-fade-up">
          <div class="flex-between" style="margin-bottom: 20px;">
            <h2>My Vehicles ({{ myVehicles.length }})</h2>
            <a routerLink="/owner/list-vehicle" class="btn btn-ghost btn-sm">+ Add Vehicle</a>
          </div>

          <div *ngIf="!loading && myVehicles.length === 0" class="empty-mini card">
            <span>🚗</span>
            <p>You haven't listed any vehicles yet.</p>
          </div>

          <div *ngIf="!loading && myVehicles.length > 0" class="vehicles-manage-list">
            <div *ngFor="let v of myVehicles" class="vehicle-manage-row card">
              <div class="booking-vehicle-info">
                <img [src]="getVehicleImage(v)" [alt]="v.brand" class="bv-img" />
                <div>
                  <h4>{{ v.brand }} {{ v.model }} ({{ v.year }})</h4>
                  <span class="booking-code">₹{{ v.basePricePerHour }}/hr · {{ v.totalTrips }} trips</span>
                </div>
              </div>
              <span class="badge" [class.badge-active]="v.available" [class.badge-cancelled]="!v.available">
                {{ v.available ? 'AVAILABLE' : 'UNAVAILABLE' }}
              </span>
              <div class="action-btns">
                <button class="btn btn-ghost btn-sm"
                        [disabled]="busyVehicleId === v.id"
                        (click)="toggleAvailability(v)">
                  {{ v.available ? '⏸️ Pause' : '▶️ Activate' }}
                </button>
                <button class="btn btn-ghost btn-sm"
                        (click)="openBlockForm(v.id)">
                  📅 Block Dates
                </button>
                <a [routerLink]="['/vehicles', v.id]" class="btn btn-ghost btn-sm">👁️ View</a>
                <button class="btn btn-ghost btn-sm danger-btn"
                        [disabled]="busyVehicleId === v.id"
                        (click)="deleteVehicle(v)">
                  🗑️ Delete
                </button>
              </div>

              <div *ngIf="blockingVehicleId === v.id" class="block-form">
                <input type="datetime-local" class="form-input" [(ngModel)]="blockFrom" />
                <input type="datetime-local" class="form-input" [(ngModel)]="blockTo" />
                <input type="text" class="form-input" placeholder="Reason (optional)" [(ngModel)]="blockReason" />
                <button class="btn btn-primary btn-sm"
                        [disabled]="!blockFrom || !blockTo || busyVehicleId === v.id"
                        (click)="submitBlock(v.id)">
                  Save Block
                </button>
                <button class="btn btn-ghost btn-sm" (click)="blockingVehicleId = null">Cancel</button>
              </div>
            </div>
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
                <button class="btn btn-primary btn-sm" [disabled]="busyBookingId === b.id" (click)="confirm(b.id)">✅ Confirm</button>
                <button class="btn btn-ghost btn-sm danger-btn" [disabled]="busyBookingId === b.id" (click)="reject(b.id)">✕ Reject</button>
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

    .loading-list, .vehicles-manage-list, .bookings-list { display: flex; flex-direction: column; gap: 12px; }
    .skeleton-row { height: 80px; animation: shimmer 1.5s infinite; }
    @keyframes shimmer {
      0% { background-color: var(--bg-card); }
      50% { background-color: var(--bg-elevated); }
      100% { background-color: var(--bg-card); }
    }

    .booking-row, .vehicle-manage-row {
      display: flex; align-items: center; gap: 16px;
      flex-wrap: wrap; padding: 16px 20px;
    }
    .booking-vehicle-info { display: flex; align-items: center; gap: 12px; flex: 1; min-width: 200px; }
    .bv-img { width: 70px; height: 50px; object-fit: cover; border-radius: var(--radius-sm); }
    .booking-vehicle-info h4 { font-size: 0.95rem; margin-bottom: 2px; }
    .booking-code { font-size: 0.75rem; color: var(--primary-light); }
    .booking-dates { display: flex; align-items: center; gap: 6px; font-size: 0.85rem; color: var(--text-secondary); }
    .arrow { color: var(--text-muted); }
    .booking-amt { font-weight: 700; color: var(--success); }
    .action-btns { display: flex; gap: 8px; flex-wrap: wrap; }
    .danger-btn:hover { color: var(--danger); border-color: var(--danger); }

    .block-form {
      width: 100%; display: grid; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
      gap: 10px; padding-top: 12px; margin-top: 4px; border-top: 1px solid var(--glass-border);
      align-items: center;
    }

    .empty-mini {
      text-align: center; padding: 48px; display: flex; flex-direction: column; align-items: center; gap: 8px;
    }
    .empty-mini span { font-size: 2.5rem; }
    .empty-mini p { color: var(--text-secondary); }
  `]
})
export class OwnerDashboardComponent implements OnInit, OnDestroy {
  pendingBookings: Booking[] = [];
  myVehicles: Vehicle[] = [];
  loading = true;
  busyBookingId: number | null = null;
  busyVehicleId: number | null = null;
  blockingVehicleId: number | null = null;
  blockFrom = '';
  blockTo = '';
  blockReason = '';

  private subs = new Subscription();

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

  ngOnDestroy(): void {
    this.subs.unsubscribe();
  }

  loadDashboard(): void {
    this.loading = true;
    this.subs.add(
      forkJoin({
        analytics: this.api.getOwnerAnalytics().pipe(catchError(() => of(null))),
        listings: this.api.getMyListings(0, 10).pipe(catchError(() => of({ content: [] as Booking[] }))),
        vehicles: this.api.getMyVehicles().pipe(catchError(() => of([] as Vehicle[])))
      }).subscribe({
        next: ({ analytics, listings, vehicles }) => {
          this.myVehicles = vehicles;
          if (analytics) {
            this.stats[0].value = String(analytics.totalVehicles);
            this.stats[1].value = String(analytics.totalBookings);
            this.stats[2].value = '₹' + Number(analytics.totalRevenue ?? 0).toFixed(0);
            this.stats[3].value = analytics.averageRating > 0
              ? analytics.averageRating.toFixed(1)
              : 'New';
          }
          this.pendingBookings = listings.content.filter(b => b.status === 'PENDING');
          this.loading = false;
        },
        error: () => {
          this.loading = false;
          this.toast.show('Could not load owner dashboard.', 'error');
        }
      })
    );
  }

  getVehicleImage(v: Vehicle): string {
    return v.mediaList?.find(m => m.primary)?.url || v.mediaList?.[0]?.url || 'assets/default-vehicle.png';
  }

  toggleAvailability(v: Vehicle): void {
    this.busyVehicleId = v.id;
    this.api.toggleVehicleAvailability(v.id, !v.available).subscribe({
      next: updated => {
        this.busyVehicleId = null;
        v.available = updated.available;
        this.toast.show(`Vehicle marked ${updated.available ? 'available' : 'unavailable'}.`, 'success');
      },
      error: (err) => {
        this.busyVehicleId = null;
        this.toast.show(err?.error?.message || 'Could not update availability.', 'error');
      }
    });
  }

  openBlockForm(vehicleId: number): void {
    this.blockingVehicleId = this.blockingVehicleId === vehicleId ? null : vehicleId;
    this.blockFrom = '';
    this.blockTo = '';
    this.blockReason = '';
  }

  submitBlock(vehicleId: number): void {
    if (!this.blockFrom || !this.blockTo) return;
    const fromIso = this.blockFrom.length === 16 ? `${this.blockFrom}:00` : this.blockFrom;
    const toIso = this.blockTo.length === 16 ? `${this.blockTo}:00` : this.blockTo;
    this.busyVehicleId = vehicleId;
    this.api.blockVehicleAvailability(vehicleId, fromIso, toIso, this.blockReason || undefined).subscribe({
      next: () => {
        this.busyVehicleId = null;
        this.blockingVehicleId = null;
        this.toast.show('Vehicle dates blocked successfully.', 'success');
      },
      error: (err) => {
        this.busyVehicleId = null;
        this.toast.show(err?.error?.message || 'Could not block availability.', 'error');
      }
    });
  }

  deleteVehicle(v: Vehicle): void {
    if (!confirm(`Delete ${v.brand} ${v.model}? This hides it from search listings.`)) return;
    this.busyVehicleId = v.id;
    this.api.deleteVehicle(v.id).subscribe({
      next: () => {
        this.busyVehicleId = null;
        this.toast.show('Vehicle deleted.', 'info');
        this.loadDashboard();
      },
      error: (err) => {
        this.busyVehicleId = null;
        this.toast.show(err?.error?.message || 'Could not delete vehicle.', 'error');
      }
    });
  }

  confirm(id: number): void {
    this.busyBookingId = id;
    this.api.confirmBooking(id).subscribe({
      next: () => {
        this.busyBookingId = null;
        this.toast.show('Booking confirmed.', 'success');
        this.loadDashboard();
      },
      error: (err) => {
        this.busyBookingId = null;
        this.toast.show(err?.error?.message || 'Could not confirm booking.', 'error');
      }
    });
  }

  reject(id: number): void {
    if (!confirm('Reject this booking?')) return;
    this.busyBookingId = id;
    this.api.cancelBooking(id, 'Rejected by owner').subscribe({
      next: () => {
        this.busyBookingId = null;
        this.toast.show('Booking rejected.', 'info');
        this.loadDashboard();
      },
      error: (err) => {
        this.busyBookingId = null;
        this.toast.show(err?.error?.message || 'Could not reject booking.', 'error');
      }
    });
  }
}
