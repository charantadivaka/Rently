import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ApiService } from '../../core/services/api.service';
import { ToastService } from '../../core/services/toast.service';
import { AuthService } from '../../core/services/auth.service';
import { Booking, ReviewRequest } from '../../core/models/models';

export interface ReviewTypeOption {
  value: ReviewRequest['reviewType'];
  label: string;
  disabled: boolean;
}

export function resolveReviewOptions(booking: Booking, currentUserId: number): ReviewTypeOption[] {
  const isOwner = booking.owner?.id === currentUserId;
  const isRenter = booking.renter?.id === currentUserId;

  if (isOwner) {
    return [
      {
        value: 'OWNER_TO_RENTER',
        label: `Rate Renter (${booking.renter?.name || 'Renter'})`,
        disabled: Boolean(booking.hasReviewedUser)
      }
    ];
  }

  if (isRenter) {
    return [
      {
        value: 'RENTER_TO_VEHICLE',
        label: `Rate Vehicle (${booking.vehicle?.brand || ''} ${booking.vehicle?.model || ''})`.trim(),
        disabled: Boolean(booking.hasReviewedVehicle)
      },
      {
        value: 'RENTER_TO_OWNER',
        label: `Rate Owner (${booking.owner?.name || 'Owner'})`,
        disabled: Boolean(booking.hasReviewedUser)
      }
    ];
  }

  return [
    { value: 'RENTER_TO_VEHICLE', label: 'Rate Vehicle', disabled: false },
    { value: 'RENTER_TO_OWNER', label: 'Rate Owner', disabled: false },
    { value: 'OWNER_TO_RENTER', label: 'Rate Renter', disabled: false }
  ];
}

@Component({
  selector: 'app-leave-review',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="container review-container animate-fade-up">
      <div class="card review-card max-w-lg">
        <h2>Leave a Review</h2>
        <p class="text-secondary mb-4">
          Rate your experience for booking {{ booking ? booking.bookingCode : '#' + bookingId }}
        </p>

        <div *ngIf="loading" class="text-secondary mb-4">Loading booking details...</div>

        <div *ngIf="!loading && allReviewed" class="alert alert-info mb-4">
          You have already submitted all available reviews for this booking.
        </div>

        <form *ngIf="!loading" (ngSubmit)="submit()" #reviewForm="ngForm">
          <div class="form-group mb-4">
            <label class="form-label">Review Type</label>
            <select class="form-input" [(ngModel)]="reviewData.reviewType" name="reviewType" required>
              <option *ngFor="let opt of reviewOptions" [value]="opt.value" [disabled]="opt.disabled">
                {{ opt.label }}{{ opt.disabled ? ' (Already Reviewed)' : '' }}
              </option>
            </select>
          </div>

          <div class="form-group mb-4">
            <label class="form-label">Rating (1-5)</label>
            <div class="star-rating">
              <span *ngFor="let star of [1,2,3,4,5]" 
                    class="star" 
                    [class.active]="star <= reviewData.rating"
                    (click)="setRating(star)">★</span>
            </div>
            <input type="hidden" [(ngModel)]="reviewData.rating" name="rating" required min="1" max="5">
          </div>

          <div class="form-group mb-4">
            <label class="form-label">Comment (Optional)</label>
            <textarea class="form-input" rows="4" [(ngModel)]="reviewData.comment" name="comment" placeholder="Tell us about your experience..."></textarea>
          </div>

          <div class="actions-row mt-4">
            <button type="button" class="btn btn-ghost flex-1" (click)="cancel()">Cancel</button>
            <button type="submit" class="btn btn-primary flex-1"
                    [disabled]="reviewForm.invalid || submitting || allReviewed || reviewData.rating === 0">
              {{ submitting ? 'Submitting...' : 'Submit Review' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  `,
  styles: [`
    .review-container { padding: 40px 15px; }
    .review-card { margin: 0 auto; padding: 28px; }
    .max-w-lg { max-width: 500px; }
    h2 { font-size: 1.8rem; margin-bottom: 0.5rem; }
    
    .star-rating {
      display: flex; gap: 10px; font-size: 2.5rem; cursor: pointer;
    }
    .star { color: var(--glass-border); transition: color 0.2s, transform 0.2s; }
    .star.active { color: #f1c40f; }
    .star:hover { transform: scale(1.1); }
    
    .mb-4 { margin-bottom: 1.5rem; }
    .mt-4 { margin-top: 1.5rem; }
    .actions-row { display: flex; gap: 12px; }
    .flex-1 { flex: 1; }
  `]
})
export class LeaveReviewComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);
  route = inject(ActivatedRoute);
  router = inject(Router);
  api = inject(ApiService);
  toast = inject(ToastService);
  auth = inject(AuthService);

  bookingId!: number;
  booking: Booking | null = null;
  loading = true;
  submitting = false;
  reviewOptions: ReviewTypeOption[] = [];
  allReviewed = false;

  reviewData: ReviewRequest = {
    bookingId: 0,
    rating: 0,
    comment: '',
    reviewType: 'RENTER_TO_VEHICLE'
  };

  ngOnInit(): void {
    const idParam = this.route.snapshot.paramMap.get('bookingId');
    if (idParam) {
      this.bookingId = parseInt(idParam, 10);
      this.reviewData.bookingId = this.bookingId;
      this.loadBookingContext();
    } else {
      this.toast.show('Invalid booking ID for review', 'error');
      this.router.navigate(['/bookings']);
    }
  }

  private loadBookingContext(): void {
    const fallbackType: ReviewRequest['reviewType'] =
      this.auth.isOwner && !this.auth.currentUser?.role?.includes('RENTER')
        ? 'OWNER_TO_RENTER'
        : 'RENTER_TO_VEHICLE';

    this.api.getBookingById(this.bookingId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: booking => {
          this.booking = booking;
          const uid = this.auth.currentUser?.id ?? 0;
          this.reviewOptions = resolveReviewOptions(booking, uid);
          const firstAvailable = this.reviewOptions.find(opt => !opt.disabled);
          if (firstAvailable) {
            this.reviewData.reviewType = firstAvailable.value;
            this.allReviewed = false;
          } else {
            this.allReviewed = true;
          }
          this.loading = false;
        },
        error: () => {
          this.reviewOptions = resolveReviewOptions({} as Booking, 0);
          this.reviewData.reviewType = fallbackType;
          this.loading = false;
        }
      });
  }

  setRating(rating: number): void {
    this.reviewData.rating = rating;
  }

  submit(): void {
    if (this.reviewData.rating < 1) {
      this.toast.show('Please select a rating', 'warning');
      return;
    }

    this.submitting = true;
    this.api.submitReview(this.reviewData).subscribe({
      next: () => {
        this.toast.show('Review submitted successfully!', 'success');
        this.router.navigate(['/bookings']);
      },
      error: (err) => {
        console.error(err);
        this.submitting = false;
      }
    });
  }

  cancel(): void {
    this.router.navigate(['/bookings']);
  }
}
