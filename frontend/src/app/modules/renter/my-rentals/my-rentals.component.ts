import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../../core/services/api.service';
import { Booking } from '../../../core/models/models';

@Component({
  selector: 'app-my-rentals',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="rentals-page">
      <div class="container">

        <div class="page-header animate-fade-up">
          <div>
            <h1>My Rentals</h1>
            <p class="subtitle">Track all your bookings and rides</p>
          </div>
          <a routerLink="/vehicles" class="btn btn-primary">🔍 Find a Ride</a>
        </div>

        <!-- Status Filter Tabs -->
        <div class="status-tabs">
          <button *ngFor="let tab of tabs"
                  class="tab-btn"
                  [class.active]="selectedStatus === tab.value"
                  (click)="filterByStatus(tab.value)">
            {{ tab.icon }} {{ tab.label }}
            <span class="tab-count" *ngIf="tab.count > 0">{{ tab.count }}</span>
          </button>
        </div>

        <!-- Loading -->
        <div *ngIf="loading" class="loading-list">
          <div *ngFor="let i of [1,2,3]" class="skeleton-row card"></div>
        </div>

        <!-- Bookings List -->
        <div *ngIf="!loading && filteredBookings.length > 0" class="bookings-list animate-fade-up">
          <div *ngFor="let b of filteredBookings" class="booking-card card">

            <div class="booking-left">
              <div class="vehicle-img-wrap">
                <img [src]="b.vehicle.primaryImageUrl || 'assets/default-vehicle.png'"
                     [alt]="b.vehicle.brand" class="vehicle-img" />
              </div>
              <div class="booking-details">
                <div class="flex-between">
                  <h3>{{ b.vehicle.brand }} {{ b.vehicle.model }}</h3>
                  <span class="badge" [ngClass]="'badge-' + b.status.toLowerCase()">{{ b.status }}</span>
                </div>
                <p class="booking-code">{{ b.bookingCode }}</p>
                <div class="time-row">
                  <span class="time-item">
                    <span class="time-icon">📅</span>
                    <span>{{ b.startTime | date:'MMM d, h:mm a' }}</span>
                  </span>
                  <span class="time-arrow">→</span>
                  <span class="time-item">
                    <span>{{ b.endTime | date:'MMM d, h:mm a' }}</span>
                  </span>
                </div>
                <p class="pickup-loc" *ngIf="b.pickupLocation">
                  📍 {{ b.pickupLocation }}
                </p>
              </div>
            </div>

            <div class="booking-right">
              <div class="amount-block">
                <span class="amount-total">₹{{ b.totalAmount | number:'1.0-0' }}</span>
                <small>{{ b.totalHours | number:'1.1-1' }} hrs</small>
              </div>
              <div class="booking-actions">
                <a [routerLink]="['/bookings', b.id, 'ride']"
                   *ngIf="b.status === 'ACTIVE'"
                   class="btn btn-accent btn-sm">
                  🟢 View Ride
                </a>
                <a [routerLink]="['/bookings', b.id, 'inspect', 'PRE']"
                   *ngIf="b.status === 'CONFIRMED'"
                   class="btn btn-primary btn-sm">
                  📸 Pre-Inspection
                </a>
                <button *ngIf="b.status === 'COMPLETED' && !hasReviewed(b.id)"
                        class="btn btn-ghost btn-sm"
                        (click)="openReview(b)">
                  ⭐ Review
                </button>
                <button *ngIf="canCancel(b.status)"
                        class="btn btn-ghost btn-sm cancel-btn"
                        (click)="cancelBooking(b.id)">
                  ✕ Cancel
                </button>
              </div>
            </div>
          </div>
        </div>

        <!-- Empty State -->
        <div *ngIf="!loading && filteredBookings.length === 0" class="empty-state">
          <span>📋</span>
          <h3>No bookings found</h3>
          <p>{{ selectedStatus ? 'No ' + selectedStatus.toLowerCase() + ' bookings.' : 'You haven\'t booked any vehicles yet.' }}</p>
          <a routerLink="/vehicles" class="btn btn-primary">Browse Vehicles</a>
        </div>

        <!-- Pagination -->
        <div class="pagination" *ngIf="totalPages > 1">
          <button class="btn btn-ghost btn-sm" [disabled]="currentPage === 0" (click)="loadPage(currentPage - 1)">← Prev</button>
          <span>{{ currentPage + 1 }} / {{ totalPages }}</span>
          <button class="btn btn-ghost btn-sm" [disabled]="currentPage >= totalPages - 1" (click)="loadPage(currentPage + 1)">Next →</button>
        </div>
      </div>

      <!-- Review Modal -->
      <div class="modal-overlay" *ngIf="reviewBooking" (click)="closeReview()">
        <div class="modal-card card animate-fade-up" (click)="$event.stopPropagation()">
          <h3>Leave a Review</h3>
          <p class="modal-sub">{{ reviewBooking.vehicle.brand }} {{ reviewBooking.vehicle.model }}</p>
          <div class="star-rating">
            <button *ngFor="let s of [1,2,3,4,5]" class="star-btn"
                    [class.filled]="s <= reviewRating"
                    (click)="reviewRating = s">★</button>
          </div>
          <textarea class="form-input review-textarea"
                    placeholder="Share your experience..."
                    [(ngModel)]="reviewComment" rows="4"></textarea>
          <div class="modal-actions">
            <button class="btn btn-ghost" (click)="closeReview()">Cancel</button>
            <button class="btn btn-primary" (click)="submitReview()" [disabled]="reviewRating === 0">
              Submit Review ⭐
            </button>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .rentals-page { padding: 40px 0 80px; min-height: 100vh; }

    .page-header {
      display: flex; justify-content: space-between; align-items: flex-start;
      margin-bottom: 36px; gap: 20px; flex-wrap: wrap;
    }
    .page-header h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin-bottom: 6px; }
    .subtitle { color: var(--text-secondary); }

    .status-tabs {
      display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 28px;
    }
    .tab-btn {
      padding: 8px 16px; border-radius: var(--radius-full);
      background: var(--bg-elevated); border: 1px solid var(--glass-border);
      color: var(--text-secondary); font-size: 0.85rem; cursor: pointer;
      transition: all var(--transition); display: flex; align-items: center; gap: 6px;
    }
    .tab-btn:hover, .tab-btn.active {
      background: var(--primary); border-color: var(--primary); color: #fff;
    }
    .tab-count {
      background: rgba(255,255,255,0.2); padding: 1px 7px;
      border-radius: var(--radius-full); font-size: 0.75rem;
    }

    /* Booking Card */
    .bookings-list { display: flex; flex-direction: column; gap: 16px; }
    .booking-card {
      display: flex; align-items: flex-start; gap: 20px;
      flex-wrap: wrap; padding: 20px 24px;
    }
    .booking-left { display: flex; gap: 16px; flex: 1; min-width: 280px; }
    .vehicle-img-wrap { flex-shrink: 0; }
    .vehicle-img { width: 100px; height: 70px; object-fit: cover; border-radius: var(--radius-md); }
    .booking-details { flex: 1; }
    .booking-details h3 { font-size: 1rem; margin-bottom: 4px; }
    .booking-code { font-size: 0.75rem; color: var(--primary-light); margin-bottom: 10px; }
    .time-row { display: flex; align-items: center; gap: 8px; font-size: 0.85rem; color: var(--text-secondary); flex-wrap: wrap; }
    .time-item { display: flex; align-items: center; gap: 4px; }
    .time-arrow { color: var(--text-muted); }
    .pickup-loc { font-size: 0.8rem; color: var(--text-muted); margin-top: 6px; }

    .booking-right {
      display: flex; flex-direction: column; align-items: flex-end;
      gap: 12px; min-width: 150px;
    }
    .amount-block { text-align: right; }
    .amount-total { font-size: 1.3rem; font-weight: 800; color: var(--success); display: block; }
    .amount-block small { font-size: 0.75rem; color: var(--text-muted); }

    .booking-actions { display: flex; flex-direction: column; gap: 8px; align-items: flex-end; }
    .cancel-btn:hover { color: var(--danger); border-color: var(--danger); }

    /* Skeleton */
    .loading-list { display: flex; flex-direction: column; gap: 16px; }
    .skeleton-row { height: 100px; animation: shimmer 1.5s infinite; }
    @keyframes shimmer {
      0% { background-color: var(--bg-card); }
      50% { background-color: var(--bg-elevated); }
      100% { background-color: var(--bg-card); }
    }

    /* Empty state */
    .empty-state {
      text-align: center; padding: 80px 20px;
      display: flex; flex-direction: column; align-items: center; gap: 16px;
    }
    .empty-state span { font-size: 4rem; }
    .empty-state h3 { margin: 0; }
    .empty-state p { color: var(--text-secondary); }

    /* Pagination */
    .pagination { display: flex; align-items: center; justify-content: center; gap: 16px; margin-top: 40px; }
    .pagination span { color: var(--text-secondary); font-size: 0.875rem; }

    /* Review Modal */
    .modal-overlay {
      position: fixed; inset: 0; background: rgba(0,0,0,0.7);
      display: flex; align-items: center; justify-content: center; z-index: 999;
      padding: 20px;
    }
    .modal-card { max-width: 440px; width: 100%; padding: 32px; }
    .modal-card h3 { font-size: 1.2rem; margin-bottom: 6px; }
    .modal-sub { color: var(--text-secondary); font-size: 0.875rem; margin-bottom: 20px; }
    .star-rating { display: flex; gap: 8px; margin-bottom: 20px; }
    .star-btn {
      font-size: 2rem; background: none; border: none;
      cursor: pointer; color: var(--text-muted); transition: all var(--transition);
    }
    .star-btn.filled { color: #F7B731; }
    .star-btn:hover { transform: scale(1.2); }
    .review-textarea { resize: vertical; margin-bottom: 20px; }
    .modal-actions { display: flex; gap: 12px; justify-content: flex-end; }
  `]
})
export class MyRentalsComponent implements OnInit {
  bookings: Booking[] = [];
  filteredBookings: Booking[] = [];
  loading = true;
  currentPage = 0;
  totalPages = 1;
  selectedStatus = '';
  reviewedBookingIds = new Set<number>();

  reviewBooking: Booking | null = null;
  reviewRating = 0;
  reviewComment = '';

  tabs = [
    { value: '', label: 'All', icon: '📋', count: 0 },
    { value: 'PENDING', label: 'Pending', icon: '⏳', count: 0 },
    { value: 'CONFIRMED', label: 'Confirmed', icon: '✅', count: 0 },
    { value: 'ACTIVE', label: 'Active', icon: '🟢', count: 0 },
    { value: 'COMPLETED', label: 'Completed', icon: '🏁', count: 0 },
    { value: 'CANCELLED', label: 'Cancelled', icon: '✕', count: 0 }
  ];

  constructor(private api: ApiService) {}

  ngOnInit(): void {
    this.loadPage(0);
  }

  loadPage(page: number): void {
    this.loading = true;
    this.currentPage = page;
    this.api.getMyRentals(page, 10).subscribe({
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

  canCancel(status: string): boolean {
    return ['PENDING', 'CONFIRMED'].includes(status);
  }

  hasReviewed(bookingId: number): boolean {
    return this.reviewedBookingIds.has(bookingId);
  }

  openReview(b: Booking): void {
    this.reviewBooking = b;
    this.reviewRating = 0;
    this.reviewComment = '';
  }

  closeReview(): void {
    this.reviewBooking = null;
  }

  submitReview(): void {
    if (!this.reviewBooking || this.reviewRating === 0) return;
    // API call placeholder — would call api.submitReview(...)
    this.reviewedBookingIds.add(this.reviewBooking.id);
    this.closeReview();
  }

  cancelBooking(id: number): void {
    if (!confirm('Are you sure you want to cancel this booking?')) return;
    this.api.cancelBooking(id, 'Cancelled by renter').subscribe(() => {
      this.loadPage(this.currentPage);
    });
  }
}
