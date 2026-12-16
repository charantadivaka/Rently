import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';
import { DisputeResponse } from '../../core/models/models';

@Component({
  selector: 'app-dispute-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="container dispute-detail-container animate-fade-up">
      <div class="back-row max-w-2xl">
        <a routerLink="/disputes" class="text-secondary">&larr; Back to Disputes</a>
      </div>

      <div class="card detail-card max-w-2xl">
        <div *ngIf="loading" class="loading-state">
          <div class="spinner" style="margin: 0 auto;"></div>
          <p class="mt-2 text-secondary">Loading details...</p>
        </div>

        <div *ngIf="!loading && dispute">
          <div class="flex-between align-start mb-4">
            <div>
              <h2>Dispute for Booking #{{ dispute.booking.id }}</h2>
              <p class="text-secondary mb-0">Raised on {{ dispute.createdAt | date:'medium' }}</p>
            </div>
            <span class="badge badge-lg" [ngClass]="dispute.status.toLowerCase()">{{ dispute.status }}</span>
          </div>

          <hr class="divider" />

          <div class="info-section mb-4">
            <h3>Dispute Details</h3>
            <div class="info-grid">
              <div class="info-item">
                <span class="label">Reason</span>
                <span class="value">{{ dispute.reason | titlecase }}</span>
              </div>
              <div class="info-item">
                <span class="label">Booking Code</span>
                <span class="value">{{ dispute.booking.bookingCode }}</span>
              </div>
              <div class="info-item">
                <span class="label">Vehicle</span>
                <span class="value">{{ dispute.booking.vehicle.brand }} {{ dispute.booking.vehicle.model }}</span>
              </div>
              <div class="info-item">
                <span class="label">Raised By</span>
                <span class="value">{{ dispute.raisedBy.name }} ({{ dispute.raisedBy.email }})</span>
              </div>
            </div>
            
            <div class="mt-3">
              <span class="label mb-1">Description</span>
              <div class="description-box">{{ dispute.description }}</div>
            </div>
          </div>

          <div class="resolution-section mt-4" *ngIf="dispute.status === 'RESOLVED' || dispute.status === 'REJECTED'">
            <hr class="divider" />
            <h3 class="text-success" [class.text-danger]="dispute.status === 'REJECTED'">Resolution Details</h3>
            <div class="info-grid mt-3">
              <div class="info-item">
                <span class="label">Resolved On</span>
                <span class="value">{{ dispute.resolvedAt | date:'medium' }}</span>
              </div>
              <div class="info-item">
                <span class="label">Resolved By</span>
                <span class="value">{{ dispute.resolvedBy?.name || 'Admin' }}</span>
              </div>
            </div>
            <div class="mt-3">
              <span class="label mb-1">Admin Notes</span>
              <div class="resolution-box">{{ dispute.adminResolution }}</div>
            </div>
          </div>

          <!-- Admin Resolution Form -->
          <div class="admin-resolve mt-4" *ngIf="isAdmin && dispute.status === 'PENDING'">
            <hr class="divider" />
            <h3 class="text-accent mb-3">Admin Actions</h3>
            <div class="form-group mb-3">
              <label class="form-label">Resolution Notes</label>
              <textarea class="form-input" rows="4" [(ngModel)]="resolutionNotes" placeholder="Enter resolution details..."></textarea>
            </div>
            <div class="actions-row">
              <button class="btn btn-primary flex-1" (click)="resolveDispute()" [disabled]="!resolutionNotes || resolving">
                {{ resolving ? 'Processing...' : 'Mark as Resolved' }}
              </button>
            </div>
          </div>

        </div>
      </div>
    </div>
  `,
  styles: [`
    .dispute-detail-container { padding: 40px 15px; }
    .max-w-2xl { max-width: 700px; margin-left: auto; margin-right: auto; }
    .back-row { display: flex; align-items: center; gap: 8px; margin-bottom: 1.5rem; }
    .detail-card { padding: 28px; }
    .loading-state { text-align: center; padding: 3rem 0; }
    .align-start { align-items: flex-start; gap: 12px; flex-wrap: wrap; }
    h2 { font-size: 1.6rem; margin-bottom: 0.2rem; }
    h3 { font-size: 1.2rem; margin-bottom: 0.5rem; }
    
    .badge-lg { padding: 6px 14px; font-size: 0.85rem; }
    .badge { font-weight: 600; text-transform: uppercase; }
    .pending { background: rgba(241, 196, 15, 0.15); color: #f1c40f; }
    .resolved { background: rgba(46, 204, 113, 0.15); color: #2ecc71; }
    .rejected { background: rgba(231, 76, 60, 0.15); color: #e74c3c; }

    .info-grid {
      display: grid; grid-template-columns: 1fr 1fr; gap: 15px;
    }
    .info-item {
      background: var(--bg-elevated); padding: 12px; border-radius: var(--radius-sm); border: 1px solid var(--glass-border);
    }
    .label {
      display: block; font-size: 0.75rem; color: var(--text-secondary); margin-bottom: 4px; text-transform: uppercase; letter-spacing: 0.5px;
    }
    .value { font-size: 0.95rem; font-weight: 500; }
    
    .description-box, .resolution-box {
      background: var(--bg-elevated); padding: 15px; border-radius: var(--radius-sm); border: 1px solid var(--glass-border);
      font-size: 0.95rem; line-height: 1.5; white-space: pre-wrap;
    }
    .resolution-box { background: rgba(46, 204, 113, 0.05); border-color: rgba(46, 204, 113, 0.2); }

    .admin-resolve {
      background: rgba(52, 152, 219, 0.05);
      border: 1px dashed rgba(52, 152, 219, 0.3);
      padding: 20px; border-radius: var(--radius-md);
    }

    .actions-row { display: flex; gap: 12px; }
    .mt-2 { margin-top: 0.5rem; }
    .mt-3 { margin-top: 1rem; }
    .mt-4 { margin-top: 1.5rem; }
    .mb-0 { margin-bottom: 0; }
    .mb-1 { margin-bottom: 0.25rem; }
    .mb-3 { margin-bottom: 1rem; }
    .mb-4 { margin-bottom: 1.5rem; }
    .flex-1 { flex: 1; }

    @media (max-width: 600px) {
      .info-grid { grid-template-columns: 1fr; }
    }
  `]
})
export class DisputeDetailComponent implements OnInit {
  route = inject(ActivatedRoute);
  router = inject(Router);
  api = inject(ApiService);
  auth = inject(AuthService);
  toast = inject(ToastService);

  dispute: DisputeResponse | null = null;
  loading = true;
  resolving = false;
  resolutionNotes = '';

  get isAdmin(): boolean { return this.auth.isAdmin; }

  ngOnInit(): void {
    const idParam = this.route.snapshot.paramMap.get('id');
    if (idParam) {
      this.loadDispute(parseInt(idParam, 10));
    } else {
      this.toast.show('Invalid dispute ID', 'error');
      this.router.navigate(['/disputes']);
    }
  }

  loadDispute(id: number): void {
    this.loading = true;
    this.api.getDisputeById(id).subscribe({
      next: (res) => {
        this.dispute = res;
        this.loading = false;
      },
      error: (err) => {
        console.error(err);
        this.toast.show('Failed to load dispute details', 'error');
        this.router.navigate(['/disputes']);
      }
    });
  }

  resolveDispute(): void {
    if (!this.dispute) return;
    
    this.resolving = true;
    this.api.resolveDispute(this.dispute.id, this.resolutionNotes).subscribe({
      next: () => {
        this.toast.show('Dispute resolved successfully', 'success');
        this.loadDispute(this.dispute!.id);
        this.resolving = false;
      },
      error: (err) => {
        console.error(err);
        this.toast.show('Failed to resolve dispute', 'error');
        this.resolving = false;
      }
    });
  }
}
