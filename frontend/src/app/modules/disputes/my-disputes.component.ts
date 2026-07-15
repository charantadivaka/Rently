import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { DisputeResponse } from '../../core/models/models';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-my-disputes',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="container disputes-container page-transition">
      <div class="flex-between align-center mb-4">
        <h2>My Disputes</h2>
      </div>

      <div class="card p-4">
        <div *ngIf="loading" class="text-center py-5">
          <div class="spinner"></div>
          <p class="mt-2 text-secondary">Loading disputes...</p>
        </div>

        <div *ngIf="!loading && disputes.length === 0" class="empty-state text-center py-5">
          <div class="empty-icon">🤝</div>
          <h3>No Disputes Found</h3>
          <p class="text-secondary">You haven't raised any disputes.</p>
        </div>

        <div *ngIf="!loading && disputes.length > 0" class="dispute-list">
          <div *ngFor="let dispute of disputes" class="dispute-item flex-between align-center p-3 mb-3">
            <div class="dispute-info">
              <div class="flex align-center gap-2 mb-1">
                <strong>Booking #{{ dispute.booking.id }}</strong>
                <span class="badge" [ngClass]="dispute.status.toLowerCase()">{{ dispute.status }}</span>
              </div>
              <p class="text-secondary text-sm mb-0">
                Reason: {{ dispute.reason | titlecase }} | Raised: {{ dispute.createdAt | date:'mediumDate' }}
              </p>
            </div>
            
            <a [routerLink]="['/disputes', dispute.id]" class="btn btn-outline btn-sm">View Details</a>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .disputes-container { padding: 40px 15px; }
    
    .dispute-item {
      border: 1px solid var(--glass-border);
      border-radius: 8px;
      background: rgba(255, 255, 255, 0.02);
      transition: all 0.2s;
    }
    .dispute-item:hover { border-color: var(--primary-light); background: rgba(255, 255, 255, 0.05); }
    
    .badge {
      padding: 3px 8px;
      border-radius: 12px;
      font-size: 0.7rem;
      font-weight: 600;
      text-transform: uppercase;
    }
    .pending { background: rgba(241, 196, 15, 0.15); color: #f1c40f; }
    .resolved { background: rgba(46, 204, 113, 0.15); color: #2ecc71; }
    .rejected { background: rgba(231, 76, 60, 0.15); color: #e74c3c; }

    .empty-state { padding: 3rem; }
    .empty-icon { font-size: 3rem; margin-bottom: 1rem; opacity: 0.7; }
    
    .mb-0 { margin-bottom: 0; }
    .mb-1 { margin-bottom: 0.25rem; }
    .mb-3 { margin-bottom: 1rem; }
    .mb-4 { margin-bottom: 1.5rem; }
    .p-3 { padding: 1rem; }
    .p-4 { padding: 1.5rem; }
    .py-5 { padding-top: 3rem; padding-bottom: 3rem; }
    .mt-2 { margin-top: 0.5rem; }
  `]
})
export class MyDisputesComponent implements OnInit {
  api = inject(ApiService);
  toast = inject(ToastService);
  
  disputes: DisputeResponse[] = [];
  loading = true;

  ngOnInit(): void {
    this.api.getMyDisputes().subscribe({
      next: (res) => {
        this.disputes = res;
        this.loading = false;
      },
      error: (err) => {
        console.error(err);
        this.toast.show('Failed to load disputes', 'error');
        this.loading = false;
      }
    });
  }
}
