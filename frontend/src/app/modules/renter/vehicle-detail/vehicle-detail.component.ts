import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { catchError, forkJoin, of, Subscription } from 'rxjs';
import { ApiService } from '../../../core/services/api.service';
import { AuthService } from '../../../core/services/auth.service';
import { RazorpayService } from '../../../core/services/razorpay.service';
import { ToastService } from '../../../core/services/toast.service';
import { ReviewItem, Vehicle, VehicleAvailabilityBlock } from '../../../core/models/models';

@Component({
  selector: 'app-vehicle-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="detail-page" *ngIf="vehicle; else stateView">

      <!-- Image Gallery -->
      <div class="gallery-section">
        <div class="gallery-main">
          <img [src]="selectedImage" [alt]="vehicle.brand + ' ' + vehicle.model" class="main-image" />
          <div class="gallery-badge">
            <span class="badge-type">{{ vehicle.vehicleType }}</span>
            <span class="badge-avail" [class.available]="vehicle.available">
              {{ vehicle.available ? '✅ Available' : '❌ Unavailable' }}
            </span>
          </div>
        </div>
        <div class="gallery-thumbs" *ngIf="(vehicle.mediaList?.length || 0) > 1">
          <img *ngFor="let m of vehicle.mediaList"
               [src]="m.url"
               [class.active]="m.url === selectedImage"
               (click)="selectedImage = m.url"
               class="thumb" />
        </div>
      </div>

      <div class="container detail-layout">

        <!-- Left: Vehicle Info -->
        <div class="vehicle-info-col">
          <div class="info-header animate-fade-up">
            <div class="flex-between">
              <div>
                <h1>{{ vehicle.brand }} {{ vehicle.model }}</h1>
                <p class="vehicle-year-loc">
                  {{ vehicle.year }} · {{ vehicle.transmission }} · {{ vehicle.fuelType }}
                </p>
              </div>
              <div class="rating-block">
                <span class="rating-num">⭐ {{ vehicle.avgRating | number:'1.1-1' }}</span>
                <span class="trips-count">{{ vehicle.totalTrips }} trips</span>
              </div>
            </div>
            <p class="vehicle-location">📍 {{ vehicle.locationAddress }}</p>
          </div>

          <div class="info-cards">
            <div class="info-card card">
              <span>🪑</span>
              <div>
                <strong>{{ vehicle.seatingCapacity }}</strong>
                <small>Seats</small>
              </div>
            </div>
            <div class="info-card card">
              <span>⛽</span>
              <div>
                <strong>{{ vehicle.fuelType }}</strong>
                <small>Fuel</small>
              </div>
            </div>
            <div class="info-card card">
              <span>⚙️</span>
              <div>
                <strong>{{ vehicle.transmission }}</strong>
                <small>Transmission</small>
              </div>
            </div>
          </div>

          <div class="description card" *ngIf="vehicle.description">
            <h3>About This Vehicle</h3>
            <p>{{ vehicle.description }}</p>
          </div>

          <!-- Owner Card -->
          <div class="owner-card card">
            <h3>Your Host</h3>
            <div class="owner-info">
              <div class="owner-avatar">{{ vehicle.owner.name[0] }}</div>
              <div>
                <strong>{{ vehicle.owner.name }}</strong>
                <div class="owner-meta">
                  <span>⭐ {{ vehicle.owner.avgRating | number:'1.1-1' }}</span>
                  <span *ngIf="vehicle.owner.aadhaarVerified" class="verified-badge">✅ KYC Verified</span>
                </div>
              </div>
            </div>
          </div>

          <!-- Blocked Windows -->
          <div class="availability-card card" *ngIf="blockedWindows.length > 0">
            <h3>Unavailable Windows</h3>
            <ul class="blocked-list">
              <li *ngFor="let block of blockedWindows">
                📅 {{ block.availableFrom | date:'MMM d, h:mm a' }} → {{ block.availableTo | date:'MMM d, h:mm a' }}
                <span *ngIf="block.blockReason"> · {{ block.blockReason }}</span>
              </li>
            </ul>
          </div>

          <!-- Vehicle Reviews -->
          <div class="reviews-card card">
            <h3>Reviews ({{ reviews.length }})</h3>
            <p *ngIf="reviews.length === 0" class="no-reviews">No reviews yet for this vehicle.</p>
            <div *ngFor="let rev of reviews" class="review-item">
              <div class="flex-between">
                <strong>{{ rev.reviewerName }}</strong>
                <span class="review-stars">⭐ {{ rev.rating }}/5</span>
              </div>
              <p *ngIf="rev.comment">{{ rev.comment }}</p>
              <small>{{ rev.createdAt | date:'mediumDate' }}</small>
            </div>
          </div>
        </div>

        <!-- Right: Booking Form -->
        <div class="booking-col">
          <div class="booking-card card-glass">
            <div class="price-header">
              <span class="price-main">₹{{ vehicle.basePricePerHour }}</span>
              <span class="price-unit">/hour</span>
            </div>
            <p class="deposit-note">+ ₹{{ vehicle.securityDeposit }} security deposit (refundable)</p>

            <form (ngSubmit)="book()" #bookForm="ngForm" class="book-form">
              <div class="form-group">
                <label class="form-label">📅 Pickup Date & Time</label>
                <input type="datetime-local" class="form-input"
                       [(ngModel)]="startTime" name="startTime"
                       [min]="minDateTime" required />
              </div>
              <div class="form-group">
                <label class="form-label">🏁 Return Date & Time</label>
                <input type="datetime-local" class="form-input"
                       [(ngModel)]="endTime" name="endTime"
                       [min]="startTime || minDateTime" required />
              </div>
              <div class="form-group">
                <label class="form-label">📍 Pickup Location (optional)</label>
                <input type="text" class="form-input" placeholder="e.g. MG Road Gate 2"
                       [(ngModel)]="pickupLocation" name="pickup" />
              </div>

              <!-- Price Preview -->
              <div class="booking-error" *ngIf="timeRangeError">{{ timeRangeError }}</div>

              <div class="price-preview" *ngIf="estimatedHours > 0">
                <div class="price-row">
                  <span>{{ estimatedHours | number:'1.1-1' }} hrs × ₹{{ vehicle.basePricePerHour }}</span>
                  <span>₹{{ baseSubtotal | number:'1.0-0' }}</span>
                </div>
                <div class="price-row" *ngIf="surgeApplied">
                  <span>⚡ Weekend surge (15%)</span>
                  <span>+ ₹{{ surgeAmount | number:'1.0-0' }}</span>
                </div>
                <div class="price-row">
                  <span>Platform fee (15%)</span>
                  <span>₹{{ platformFee | number:'1.0-0' }}</span>
                </div>
                <div class="price-row">
                  <span>Security deposit</span>
                  <span>₹{{ vehicle.securityDeposit }}</span>
                </div>
                <div class="price-row total">
                  <span>Total</span>
                  <span>₹{{ totalAmount | number:'1.0-0' }}</span>
                </div>
              </div>

              <div class="booking-error" *ngIf="bookingError">{{ bookingError }}</div>

              <button type="submit" class="btn btn-primary"
                      style="width:100%; margin-top:16px;"
                      [disabled]="bookForm.invalid || !vehicle.available || booking || !hasValidTimeRange || !!timeRangeError">
                <span *ngIf="booking" class="spinner-sm"></span>
                {{ booking ? 'Booking...' : (vehicle.available ? 'Book Now 🚀' : 'Not Available') }}
              </button>
            </form>

            <div class="safety-notice">
              <span>🔒</span>
              <small>Your booking is protected by our secure payment system and KYC-verified owners.</small>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Loading skeleton or error state -->
    <ng-template #stateView>
      <div class="container" style="padding:80px 24px">
        <div *ngIf="vehicleLoading" class="skeleton-detail">
          <div class="skel-img"></div>
          <div class="skel-info">
            <div class="skel-line long"></div>
            <div class="skel-line medium"></div>
            <div class="skel-line short"></div>
          </div>
        </div>
        <div *ngIf="!vehicleLoading && vehicleLoadError" class="empty-state card">
          <span>😕</span>
          <h3>{{ vehicleLoadError }}</h3>
          <a routerLink="/vehicles" class="btn btn-primary">Browse Available Vehicles</a>
        </div>
      </div>
    </ng-template>
  `,
  styles: [`
    .detail-page { padding-bottom: 80px; }

    /* Gallery */
    .gallery-section { background: var(--bg-surface); margin-bottom: 0; }
    .gallery-main { position: relative; height: 400px; overflow: hidden; }
    .main-image { width: 100%; height: 100%; object-fit: cover; }
    .gallery-badge {
      position: absolute; top: 20px; left: 20px;
      display: flex; gap: 10px;
    }
    .badge-type {
      background: rgba(0,0,0,0.6); backdrop-filter: blur(8px);
      color: #fff; padding: 6px 14px; border-radius: var(--radius-full);
      font-size: 0.8rem; font-weight: 600;
    }
    .badge-avail {
      background: rgba(0,0,0,0.6); backdrop-filter: blur(8px);
      color: var(--danger); padding: 6px 14px; border-radius: var(--radius-full);
      font-size: 0.8rem; font-weight: 600;
    }
    .badge-avail.available { color: var(--success); }

    .gallery-thumbs {
      display: flex; gap: 8px; padding: 12px 24px;
      overflow-x: auto;
    }
    .thumb {
      width: 80px; height: 60px; object-fit: cover;
      border-radius: var(--radius-sm); cursor: pointer;
      border: 2px solid transparent; transition: all var(--transition);
      flex-shrink: 0;
    }
    .thumb.active { border-color: var(--primary); }

    /* Layout */
    .detail-layout {
      display: grid; grid-template-columns: 1fr 380px;
      gap: 40px; padding-top: 40px; align-items: start;
    }
    @media (max-width: 900px) {
      .detail-layout { grid-template-columns: 1fr; }
      .gallery-main { height: 250px; }
    }

    /* Info Column */
    .info-header { margin-bottom: 24px; }
    .info-header h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin-bottom: 6px; }
    .vehicle-year-loc, .vehicle-location { color: var(--text-secondary); font-size: 0.875rem; }
    .vehicle-location { margin-top: 8px; }

    .rating-block { text-align: right; }
    .rating-num { display: block; font-size: 1.2rem; font-weight: 700; color: var(--primary-light); }
    .trips-count { font-size: 0.75rem; color: var(--text-muted); }

    .info-cards { display: flex; gap: 12px; margin-bottom: 24px; flex-wrap: wrap; }
    .info-card {
      flex: 1; min-width: 100px; display: flex; align-items: center; gap: 12px;
      padding: 16px;
    }
    .info-card span { font-size: 1.5rem; }
    .info-card strong { display: block; font-size: 0.95rem; }
    .info-card small { font-size: 0.75rem; color: var(--text-secondary); }

    .description { margin-bottom: 24px; }
    .description h3 { font-size: 1rem; margin-bottom: 12px; }
    .description p { font-size: 0.9rem; color: var(--text-secondary); line-height: 1.7; }

    .owner-card h3 { font-size: 1rem; margin-bottom: 16px; }
    .owner-info { display: flex; align-items: center; gap: 14px; }
    .owner-avatar {
      width: 48px; height: 48px; border-radius: 50%;
      background: linear-gradient(135deg, var(--primary), var(--accent));
      display: flex; align-items: center; justify-content: center;
      font-weight: 700; font-size: 1.2rem; color: #fff;
    }
    .owner-info strong { display: block; font-size: 0.95rem; margin-bottom: 4px; }
    .owner-meta { display: flex; gap: 12px; align-items: center; font-size: 0.8rem; }
    .verified-badge { background: rgba(46,204,113,0.15); color: var(--success); padding: 2px 8px; border-radius: var(--radius-full); }

    /* Booking Card */
    .booking-col { position: sticky; top: 100px; }
    .booking-card { padding: 32px; }
    .price-header { display: flex; align-items: baseline; gap: 4px; margin-bottom: 4px; }
    .price-main { font-size: 2rem; font-weight: 800; color: var(--primary-light); }
    .price-unit { color: var(--text-secondary); }
    .deposit-note { font-size: 0.8rem; color: var(--text-muted); margin-bottom: 24px; }

    .book-form { margin-top: 20px; }

    .price-preview {
      background: var(--bg-elevated); border-radius: var(--radius-md);
      padding: 16px; margin-top: 8px;
      display: flex; flex-direction: column; gap: 10px;
    }
    .price-row { display: flex; justify-content: space-between; font-size: 0.875rem; color: var(--text-secondary); }
    .price-row.total {
      border-top: 1px solid var(--glass-border); padding-top: 10px;
      color: var(--text-primary); font-weight: 700; font-size: 1rem;
    }

    .booking-error {
      background: rgba(231,76,60,0.1); border: 1px solid rgba(231,76,60,0.3);
      color: var(--danger); border-radius: var(--radius-sm);
      padding: 10px 14px; font-size: 0.875rem; margin-top: 12px;
    }

    .safety-notice {
      display: flex; gap: 8px; align-items: flex-start;
      margin-top: 16px; padding: 12px;
      background: rgba(46,204,113,0.05); border-radius: var(--radius-sm);
    }
    .safety-notice small { font-size: 0.75rem; color: var(--text-muted); line-height: 1.4; }

    .spinner-sm {
      width: 16px; height: 16px; border: 2px solid rgba(255,255,255,0.3);
      border-top-color: #fff; border-radius: 50%;
      animation: spin 0.8s linear infinite; display: inline-block;
    }

    /* Skeleton */
    .skeleton-detail { display: grid; grid-template-columns: 1fr 380px; gap: 40px; }
    .skel-img { height: 350px; background: var(--bg-card); border-radius: var(--radius-lg); animation: shimmer 1.5s infinite; }
    .skel-info { display: flex; flex-direction: column; gap: 12px; padding-top: 20px; }
    .skel-line { height: 20px; background: var(--bg-card); border-radius: 4px; animation: shimmer 1.5s infinite; }
    .skel-line.long { width: 80%; }
    .skel-line.medium { width: 60%; }
    .skel-line.short { width: 40%; }
    @keyframes shimmer { to { background-position: -200% 0; } }

    .availability-card, .reviews-card { margin-top: 20px; }
    .availability-card h3, .reviews-card h3 { font-size: 1rem; margin-bottom: 12px; }
    .blocked-list { list-style: none; display: flex; flex-direction: column; gap: 8px; font-size: 0.85rem; color: var(--warning); }
    .no-reviews { font-size: 0.875rem; color: var(--text-secondary); }
    .review-item { padding: 12px 0; border-top: 1px solid var(--glass-border); }
    .review-item:first-of-type { border-top: none; padding-top: 0; }
    .review-item p { font-size: 0.875rem; color: var(--text-secondary); margin: 6px 0; }
    .review-item small { font-size: 0.75rem; color: var(--text-muted); }
    .review-stars { font-size: 0.85rem; font-weight: 700; color: #f1c40f; }
  `]
})
export class VehicleDetailComponent implements OnInit, OnDestroy {
  vehicle: Vehicle | null = null;
  vehicleLoading = true;
  vehicleLoadError = '';
  reviews: ReviewItem[] = [];
  blockedWindows: VehicleAvailabilityBlock[] = [];
  selectedImage = '';
  startTime = '';
  endTime = '';
  pickupLocation = '';
  booking = false;
  bookingError = '';
  private subs = new Subscription();

  get minDateTime(): string {
    const d = new Date();
    d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
    return d.toISOString().slice(0, 16);
  }

  get hasValidTimeRange(): boolean {
    if (!this.startTime || !this.endTime) return false;
    return new Date(this.endTime).getTime() > new Date(this.startTime).getTime();
  }

  get timeRangeError(): string {
    if (this.startTime && new Date(this.startTime).getTime() <= Date.now()) {
      return 'Pickup time must be in the future.';
    }
    if (this.startTime && this.endTime && !this.hasValidTimeRange) {
      return 'Return time must be after pickup time.';
    }
    return '';
  }

  get estimatedHours(): number {
    if (!this.hasValidTimeRange) return 0;
    const diff = new Date(this.endTime).getTime() - new Date(this.startTime).getTime();
    return Math.max(0, diff / 3600000);
  }

  get surgeApplied(): boolean {
    if (!this.startTime) return false;
    const start = new Date(this.startTime);
    if (Number.isNaN(start.getTime())) return false;
    if (!this.endTime) {
      const day = start.getDay();
      return day === 0 || day === 6;
    }
    const end = new Date(this.endTime);
    if (Number.isNaN(end.getTime()) || end.getTime() < start.getTime()) {
      const day = start.getDay();
      return day === 0 || day === 6;
    }
    const cursor = new Date(start.getFullYear(), start.getMonth(), start.getDate());
    const last = new Date(end.getFullYear(), end.getMonth(), end.getDate());
    while (cursor.getTime() <= last.getTime()) {
      const day = cursor.getDay();
      if (day === 0 || day === 6) return true;
      cursor.setDate(cursor.getDate() + 1);
    }
    return false;
  }

  get baseSubtotal(): number {
    if (!this.vehicle) return 0;
    return this.estimatedHours * this.vehicle.basePricePerHour;
  }

  get baseAmount(): number {
    let amt = this.baseSubtotal;
    if (this.surgeApplied) amt *= 1.15;
    return amt;
  }

  get surgeAmount(): number {
    if (!this.vehicle || !this.surgeApplied) return 0;
    return this.baseSubtotal * 0.15;
  }

  get platformFee(): number {
    return this.baseAmount * 0.15;
  }

  get totalAmount(): number {
    if (!this.vehicle) return 0;
    return this.baseAmount + this.platformFee + this.vehicle.securityDeposit;
  }

  constructor(
    private route: ActivatedRoute,
    private api: ApiService,
    private auth: AuthService,
    private razorpay: RazorpayService,
    private toast: ToastService,
    private router: Router
  ) {}

  ngOnInit(): void {
    const id = Number(this.route.snapshot.params['id']);
    this.vehicleLoading = true;
    this.vehicleLoadError = '';

    this.subs.add(
      forkJoin({
        vehicle: this.api.getVehicle(id),
        reviewsPage: this.api.getVehicleReviews(id, 0, 5).pipe(catchError(() => of({ content: [] as ReviewItem[] }))),
        availability: this.api.getVehicleAvailability(id).pipe(catchError(() => of([] as VehicleAvailabilityBlock[])))
      }).subscribe({
        next: ({ vehicle, reviewsPage, availability }) => {
          this.vehicle = vehicle;
          this.reviews = reviewsPage.content;
          this.blockedWindows = availability.filter(a => a.blocked);
          this.selectedImage = vehicle.mediaList?.find(m => m.primary)?.url
            || vehicle.mediaList?.[0]?.url
            || 'assets/default-vehicle.png';
          this.vehicleLoading = false;
        },
        error: () => {
          this.vehicleLoading = false;
          this.vehicleLoadError = 'Vehicle not found or unavailable.';
        }
      })
    );
  }

  ngOnDestroy(): void {
    this.subs.unsubscribe();
  }

  book(): void {
    if (!this.auth.isLoggedIn) {
      this.router.navigate(['/auth/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }
    if (!this.hasValidTimeRange || this.timeRangeError) {
      this.bookingError = this.timeRangeError || 'Please select a valid pickup and return time.';
      return;
    }
    this.booking = true;
    this.bookingError = '';

    this.api.createBooking({
      vehicleId: this.vehicle!.id,
      startTime: this.toLocalDateTimeString(this.startTime),
      endTime: this.toLocalDateTimeString(this.endTime),
      pickupLocation: this.pickupLocation || undefined
    }).subscribe({
      next: (createdBooking) => {
        this.razorpay.payForBooking(createdBooking).subscribe({
          next: (result) => {
            if (result === 'verified') {
              this.toast.show('Payment verified! Booking confirmed.', 'success');
            } else {
              this.toast.show('Booking saved as Pending. Pay from My Rentals to confirm.', 'info');
            }
            this.router.navigate(['/bookings']);
          },
          error: () => {
            this.toast.show('Booking created as Pending. Complete payment from My Rentals.', 'info');
            this.router.navigate(['/bookings']);
          }
        });
      },
      error: (err) => {
        this.booking = false;
        this.bookingError = err?.error?.message || 'Booking failed. Please try again.';
      }
    });
  }

  private toLocalDateTimeString(value: string): string {
    return value.length === 16 ? `${value}:00` : value;
  }
}
