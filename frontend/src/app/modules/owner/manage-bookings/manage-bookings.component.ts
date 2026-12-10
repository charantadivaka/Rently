import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../../core/services/api.service';
import { ToastService } from '../../../core/services/toast.service';
import { Booking } from '../../../core/models/models';

@Component({
  selector: 'app-manage-bookings',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="manage-page">
      <div class="container">

        <div class="page-header animate-fade-up">
          <div>
            <h1>📋 Manage Bookings</h1>
            <p class="subtitle">Review and respond to rental requests for your vehicles</p>
          </div>
        </div>

        <!-- Status Filter -->
        <div class="status-tabs">
          <button *ngFor="let tab of tabs"
                  class="tab-btn" [class.active]="selectedStatus === tab.value"
                  (click)="filterByStatus(tab.value)">
            {{ tab.icon }} {{ tab.label }}
            <span class="tab-count" *ngIf="tab.count > 0">{{ tab.count }}</span>
          </button>
        </div>

        <!-- Loading -->
        <div *ngIf="loading" class="loading-list">
          <div *ngFor="let i of [1,2,3]" class="skeleton-row card"></div>
        </div>

        <!-- Booking Cards -->
        <div *ngIf="!loading && filteredBookings.length > 0" class="bookings-list animate-fade-up">
          <div *ngFor="let b of filteredBookings" class="booking-card card">

            <div class="booking-left">
              <img [src]="b.vehicle.primaryImageUrl || 'assets/default-vehicle.png'"
                   [alt]="b.vehicle.brand" class="bv-img" />
              <div class="booking-info">
                <div class="info-top flex-between">
                  <h3>{{ b.vehicle.brand }} {{ b.vehicle.model }}</h3>
                  <span class="badge" [ngClass]="'badge-' + b.status.toLowerCase()">{{ b.status }}</span>
                </div>
                <p class="booking-code">{{ b.bookingCode }}</p>
                <div class="time-info">
                  <span>📅 {{ b.startTime | date:'MMM d, h:mm a' }}</span>
                  <span class="arrow">→</span>
                  <span>{{ b.endTime | date:'MMM d, h:mm a' }}</span>
                </div>
                <p class="pickup" *ngIf="b.pickupLocation">📍 {{ b.pickupLocation }}</p>
              </div>
            </div>

            <div class="booking-right">
              <div class="amount-block">
                <span class="amount">₹{{ b.totalAmount | number:'1.0-0' }}</span>
                <small>Total · {{ b.totalHours | number:'1.1-1' }}hrs</small>
              </div>
              <div class="owner-payout">
                <span>Your payout:</span>
                <strong>₹{{ getOwnerPayout(b) | number:'1.0-0' }}</strong>
              </div>
              <div class="booking-actions">
                <ng-container *ngIf="b.status === 'PENDING'">
                  <button class="btn btn-primary btn-sm" (click)="confirm(b.id)">
                    ✅ Confirm
                  </button>
                  <button class="btn btn-ghost btn-sm danger-btn" (click)="reject(b.id)">
                    ✕ Reject
                  </button>
                </ng-container>
                <ng-container *ngIf="b.status === 'CONFIRMED'">
                  <span class="status-hint">⏳ Awaiting renter pre-inspection & ride start</span>
                  <button class="btn btn-ghost btn-sm danger-btn" (click)="reject(b.id)">
                    ✕ Cancel Booking
                  </button>
                </ng-container>
                <ng-container *ngIf="b.status === 'ACTIVE'">
                  <a [routerLink]="['/bookings', b.id, 'inspect', 'POST']"
                     class="btn btn-ghost btn-sm">
                    📸 Post-Inspection
                  </a>
                  <button class="btn btn-primary btn-sm" (click)="completeRide(b.id)">
                    🏁 Mark Complete
                  </button>
                </ng-container>
                <ng-container *ngIf="b.status === 'COMPLETED' && !b.hasReviewed">
                  <a [routerLink]="['/reviews/leave', b.id]"
                     class="btn btn-ghost btn-sm">
                    ⭐ Review Renter
                  </a>
                </ng-container>
              </div>
            </div>
          </div>
        </div>

        <!-- Empty State -->
        <div *ngIf="!loading && filteredBookings.length === 0" class="empty-state">
          <span>📋</span>
          <h3>No bookings</h3>
          <p>{{ selectedStatus ? 'No ' + selectedStatus.toLowerCase() + ' bookings for your vehicles.' : 'You have no bookings yet.' }}</p>
        </div>

        <!-- Pagination -->
        <div class="pagination" *ngIf="totalPages > 1">
          <button class="btn btn-ghost btn-sm" [disabled]="currentPage === 0" (click)="loadPage(currentPage - 1)">← Prev</button>
          <span>{{ currentPage + 1 }} / {{ totalPages }}</span>
          <button class="btn btn-ghost btn-sm" [disabled]="currentPage >= totalPages - 1" (click)="loadPage(currentPage + 1)">Next →</button>
        </div>

      </div>
    </div>
  `,
  styles: [`
    .manage-page { padding: 40px 0 80px; min-height: 100vh; }

    .page-header { margin-bottom: 36px; }
    .page-header h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin-bottom: 6px; }
    .subtitle { color: var(--text-secondary); }

    .status-tabs { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 28px; }
    .tab-btn {
      padding: 8px 16px; border-radius: var(--radius-full);
      background: var(--bg-elevated); border: 1px solid var(--glass-border);
      color: var(--text-secondary); font-size: 0.85rem; cursor: pointer;
      transition: all var(--transition); display: flex; align-items: center; gap: 6px;
    }
    .tab-btn:hover, .tab-btn.active { background: var(--primary); border-color: var(--primary); color: #fff; }
    .tab-count {
      background: rgba(255,255,255,0.2); padding: 1px 7px;
      border-radius: var(--radius-full); font-size: 0.75rem;
    }

    .loading-list { display: flex; flex-direction: column; gap: 12px; }
    .skeleton-row { height: 100px; animation: shimmer 1.5s infinite; }
    @keyframes shimmer {
      0% { background-color: var(--bg-card); }
      50% { background-color: var(--bg-elevated); }
      100% { background-color: var(--bg-card); }
    }

    .bookings-list { display: flex; flex-direction: column; gap: 16px; }
    .booking-card {
      display: flex; align-items: flex-start; gap: 20px;
      flex-wrap: wrap; padding: 20px 24px;
    }

    .booking-left { display: flex; gap: 16px; flex: 1; min-width: 280px; }
    .bv-img { width: 100px; height: 70px; object-fit: cover; border-radius: var(--radius-md); flex-shrink: 0; }
    .booking-info { flex: 1; }
    .info-top { margin-bottom: 4px; }
    .booking-info h3 { font-size: 1rem; }
    .booking-code { font-size: 0.75rem; color: var(--primary-light); margin-bottom: 8px; }
    .time-info { display: flex; align-items: center; gap: 6px; font-size: 0.85rem; color: var(--text-secondary); flex-wrap: wrap; }
    .arrow { color: var(--text-muted); }
    .pickup { font-size: 0.8rem; color: var(--text-muted); margin-top: 6px; }

    .booking-right {
      display: flex; flex-direction: column; align-items: flex-end; gap: 10px; min-width: 160px;
    }
    .amount-block { text-align: right; }
    .amount { font-size: 1.3rem; font-weight: 800; color: var(--success); display: block; }
    .amount-block small { font-size: 0.75rem; color: var(--text-muted); }
    .owner-payout { font-size: 0.8rem; color: var(--text-secondary); text-align: right; }
    .owner-payout strong { color: var(--primary-light); }

    .booking-actions { display: flex; gap: 8px; flex-wrap: wrap; justify-content: flex-end; align-items: center; }
    .status-hint { font-size: 0.75rem; color: var(--text-muted); }
    .danger-btn:hover { color: var(--danger); border-color: var(--danger); }

    .empty-state {
      text-align: center; padding: 80px 20px;
      display: flex; flex-direction: column; align-items: center; gap: 12px;
    }
    .empty-state span { font-size: 4rem; }
    .empty-state h3 { margin: 0; }
    .empty-state p { color: var(--text-secondary); }

    .pagination { display: flex; align-items: center; justify-content: center; gap: 16px; margin-top: 40px; }
    .pagination span { color: var(--text-secondary); font-size: 0.875rem; }
  `]
})
export class ManageBookingsComponent implements OnInit {
  bookings: Booking[] = [];
  filteredBookings: Booking[] = [];
  loading = true;
  currentPage = 0;
  totalPages = 1;
  selectedStatus = '';

  tabs = [
    { value: '', label: 'All', icon: '📋', count: 0 },
    { value: 'PENDING', label: 'Pending', icon: '⏳', count: 0 },
    { value: 'CONFIRMED', label: 'Confirmed', icon: '✅', count: 0 },
    { value: 'ACTIVE', label: 'Active', icon: '🟢', count: 0 },
    { value: 'COMPLETED', label: 'Completed', icon: '🏁', count: 0 },
    { value: 'CANCELLED', label: 'Cancelled', icon: '✕', count: 0 }
  ];

  constructor(private api: ApiService, private toast: ToastService) {}

  ngOnInit(): void { this.loadPage(0); }

  loadPage(page: number): void {
    this.loading = true;
    this.currentPage = page;
    this.api.getMyListings(page, 10).subscribe({
      next: (res) => {
        this.bookings = res.content;
        this.totalPages = res.totalPages;
        this.updateTabCounts();
        this.applyFilter();
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  filterByStatus(status: string): void {
    this.selectedStatus = status;
    this.applyFilter();
  }

  applyFilter(): void {
    this.filteredBookings = this.selectedStatus
      ? this.bookings.filter(b => b.status === this.selectedStatus)
      : this.bookings;
  }

  updateTabCounts(): void {
    this.tabs[0].count = this.bookings.length;
    ['PENDING', 'CONFIRMED', 'ACTIVE', 'COMPLETED', 'CANCELLED'].forEach((s, i) => {
      this.tabs[i + 1].count = this.bookings.filter(b => b.status === s).length;
    });
  }

  getOwnerPayout(booking: Booking): number {
    if (booking.ownerPayout !== undefined && booking.ownerPayout !== null) {
      return booking.ownerPayout;
    }
    return Math.max(0, (booking.baseAmount || 0) - (booking.platformFee || 0));
  }

  confirm(id: number): void {
    this.api.confirmBooking(id).subscribe({
      next: () => {
        this.toast.show('Booking confirmed.', 'success');
        this.loadPage(this.currentPage);
      }
    });
  }

  reject(id: number): void {
    if (!confirm('Cancel/reject this booking?')) return;
    this.api.cancelBooking(id, 'Cancelled by owner').subscribe({
      next: () => {
        this.toast.show('Booking cancelled.', 'info');
        this.loadPage(this.currentPage);
      }
    });
  }

  completeRide(id: number): void {
    if (!confirm('Mark this ride as complete?')) return;
    this.api.completeRide(id).subscribe({
      next: () => {
        this.toast.show('Ride marked as completed.', 'success');
        this.loadPage(this.currentPage);
      }
    });
  }
}
