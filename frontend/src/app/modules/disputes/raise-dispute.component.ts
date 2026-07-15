import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { ToastService } from '../../core/services/toast.service';
import { DisputeRequest } from '../../core/models/models';

@Component({
  selector: 'app-raise-dispute',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="container dispute-container page-transition">
      <div class="card p-4 mx-auto max-w-lg">
        <h2 class="text-danger">Raise a Dispute</h2>
        <p class="text-secondary mb-4">Report an issue for booking #{{ bookingId }}</p>

        <form (ngSubmit)="submit()" #disputeForm="ngForm">
          <div class="form-group mb-4">
            <label class="form-label">Reason</label>
            <select class="form-control" [(ngModel)]="disputeData.reason" name="reason" required>
              <option value="" disabled selected>Select a reason</option>
              <option value="VEHICLE_DAMAGE">Vehicle Damage</option>
              <option value="PAYMENT_ISSUE">Payment Issue</option>
              <option value="LATE_RETURN">Late Return</option>
              <option value="UNACCEPTABLE_CONDITION">Unacceptable Condition</option>
              <option value="OTHER">Other</option>
            </select>
          </div>

          <div class="form-group mb-4">
            <label class="form-label">Description</label>
            <textarea class="form-control" rows="5" [(ngModel)]="disputeData.description" name="description" required 
                      placeholder="Please provide detailed information about the issue..."></textarea>
          </div>

          <div class="alert alert-warning mb-4">
            <small><strong>Note:</strong> Raising a dispute will notify the admin team. False claims may result in account suspension.</small>
          </div>

          <div class="actions flex gap-3 mt-4">
            <button type="button" class="btn btn-outline flex-1" (click)="cancel()">Cancel</button>
            <button type="submit" class="btn btn-danger flex-1" [disabled]="disputeForm.invalid || submitting">
              {{ submitting ? 'Submitting...' : 'Submit Dispute' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  `,
  styles: [`
    .dispute-container { padding: 40px 15px; }
    .max-w-lg { max-width: 500px; }
    h2 { font-size: 1.8rem; margin-bottom: 0.5rem; }
    .text-danger { color: var(--danger); }
    .btn-danger {
      background: var(--danger);
      color: white;
      border: none;
      padding: 10px 20px;
      border-radius: 8px;
      cursor: pointer;
      font-weight: 600;
    }
    .btn-danger:hover { opacity: 0.9; }
    .btn-danger:disabled { opacity: 0.5; cursor: not-allowed; }
    
    .alert-warning {
      background: rgba(241, 196, 15, 0.15);
      border: 1px solid rgba(241, 196, 15, 0.3);
      padding: 12px;
      border-radius: 8px;
      color: #f1c40f;
    }
    .flex-1 { flex: 1; }
  `]
})
export class RaiseDisputeComponent implements OnInit {
  route = inject(ActivatedRoute);
  router = inject(Router);
  api = inject(ApiService);
  toast = inject(ToastService);

  bookingId!: number;
  submitting = false;
  
  disputeData: DisputeRequest = {
    bookingId: 0,
    reason: '',
    description: ''
  };

  ngOnInit(): void {
    const idParam = this.route.snapshot.paramMap.get('bookingId');
    if (idParam) {
      this.bookingId = parseInt(idParam, 10);
      this.disputeData.bookingId = this.bookingId;
    } else {
      this.toast.show('Invalid booking ID for dispute', 'error');
      this.router.navigate(['/bookings']);
    }
  }

  submit(): void {
    this.submitting = true;
    this.api.raiseDispute(this.disputeData).subscribe({
      next: () => {
        this.toast.show('Dispute raised successfully. Admin team will review it soon.', 'success');
        this.router.navigate(['/disputes']);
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
