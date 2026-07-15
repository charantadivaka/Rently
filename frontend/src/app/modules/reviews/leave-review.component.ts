import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { ToastService } from '../../core/services/toast.service';
import { ReviewRequest } from '../../core/models/models';

@Component({
  selector: 'app-leave-review',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="container review-container page-transition">
      <div class="card p-4 mx-auto max-w-lg">
        <h2>Leave a Review</h2>
        <p class="text-secondary mb-4">Rate your experience for booking #{{ bookingId }}</p>

        <form (ngSubmit)="submit()" #reviewForm="ngForm">
          <div class="form-group mb-4">
            <label class="form-label">Review Type</label>
            <select class="form-control" [(ngModel)]="reviewData.reviewType" name="reviewType" required>
              <option value="RENTER_TO_VEHICLE">Rate Vehicle</option>
              <option value="RENTER_TO_OWNER">Rate Owner</option>
              <option value="OWNER_TO_RENTER">Rate Renter</option>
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
            <textarea class="form-control" rows="4" [(ngModel)]="reviewData.comment" name="comment" placeholder="Tell us about your experience..."></textarea>
          </div>

          <div class="actions flex gap-3 mt-4">
            <button type="button" class="btn btn-outline flex-1" (click)="cancel()">Cancel</button>
            <button type="submit" class="btn btn-primary flex-1" [disabled]="reviewForm.invalid || submitting || reviewData.rating === 0">
              {{ submitting ? 'Submitting...' : 'Submit Review' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  `,
  styles: [`
    .review-container { padding: 40px 15px; }
    .max-w-lg { max-width: 500px; }
    h2 { font-size: 1.8rem; margin-bottom: 0.5rem; }
    
    .star-rating {
      display: flex; gap: 10px; font-size: 2.5rem; cursor: pointer;
    }
    .star { color: var(--glass-border); transition: color 0.2s; }
    .star.active { color: #f1c40f; }
    .star:hover { transform: scale(1.1); }
    
    .flex-1 { flex: 1; }
  `]
})
export class LeaveReviewComponent implements OnInit {
  route = inject(ActivatedRoute);
  router = inject(Router);
  api = inject(ApiService);
  toast = inject(ToastService);

  bookingId!: number;
  submitting = false;
  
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
    } else {
      this.toast.show('Invalid booking ID for review', 'error');
      this.router.navigate(['/bookings']);
    }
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
