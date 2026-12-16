import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { forkJoin, of } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { ApiService } from '../../core/services/api.service';
import { ToastService } from '../../core/services/toast.service';
import { AuthService } from '../../core/services/auth.service';
import { KycDocument } from '../../core/models/models';

@Component({
  selector: 'app-kyc',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="container kyc-container animate-fade-up">
      <div class="card kyc-card max-w-2xl">
        <h2>Verify Your Identity (KYC)</h2>
        <p class="text-secondary mb-4">
          To ensure platform safety, we require you to upload your Aadhaar and Driving License.
        </p>

        <div class="upload-section">
          <h3>Aadhaar Card</h3>
          <div class="status-badge"
               [class.verified]="aadhaarStatus === 'VERIFIED'"
               [class.rejected]="aadhaarStatus === 'REJECTED'"
               [class.pending]="aadhaarStatus !== 'VERIFIED' && aadhaarStatus !== 'REJECTED'">
            {{ statusLabel(aadhaarStatus) }}
          </div>
          <p class="rejection-note" *ngIf="aadhaarDoc?.status === 'REJECTED' && aadhaarDoc?.rejectionReason">
            Rejection reason: {{ aadhaarDoc?.rejectionReason }}
          </p>
          <p class="text-sm text-secondary mt-2">Upload a clear photo of your Aadhaar card.</p>
          <div class="file-input-wrapper">
            <input type="file" accept=".jpg,.jpeg,.png,.webp,.pdf,image/jpeg,image/png,image/webp,application/pdf"
                   (change)="onFileSelected($event, 'aadhaar')"
                   [disabled]="aadhaarLocked || uploadingAadhaar" />
            <button class="btn btn-ghost" [disabled]="!aadhaarFile || aadhaarLocked || uploadingAadhaar" (click)="upload('aadhaar')">
              {{ uploadingAadhaar ? 'Uploading...' : 'Upload Aadhaar' }}
            </button>
          </div>
        </div>

        <hr class="divider" />

        <div class="upload-section">
          <h3>Driving License</h3>
          <div class="status-badge"
               [class.verified]="dlStatus === 'VERIFIED'"
               [class.rejected]="dlStatus === 'REJECTED'"
               [class.pending]="dlStatus !== 'VERIFIED' && dlStatus !== 'REJECTED'">
            {{ statusLabel(dlStatus) }}
          </div>
          <p class="rejection-note" *ngIf="dlDoc?.status === 'REJECTED' && dlDoc?.rejectionReason">
            Rejection reason: {{ dlDoc?.rejectionReason }}
          </p>
          <p class="text-sm text-secondary mt-2">Upload a clear photo of your Driving License.</p>
          <div class="file-input-wrapper">
            <input type="file" accept=".jpg,.jpeg,.png,.webp,.pdf,image/jpeg,image/png,image/webp,application/pdf"
                   (change)="onFileSelected($event, 'dl')"
                   [disabled]="dlLocked || uploadingDl" />
            <button class="btn btn-ghost" [disabled]="!dlFile || dlLocked || uploadingDl" (click)="upload('dl')">
              {{ uploadingDl ? 'Uploading...' : 'Upload Driving License' }}
            </button>
          </div>
        </div>

        <div class="actions-center mt-5">
          <button class="btn btn-primary" (click)="router.navigate(['/profile'])">Go to Profile</button>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .kyc-container { padding: 40px 15px; }
    .kyc-card { margin: 0 auto; padding: 28px; }
    .max-w-2xl { max-width: 600px; }
    .upload-section { margin-bottom: 1.5rem; }
    h2 { font-size: 1.8rem; margin-bottom: 0.5rem; }
    h3 { font-size: 1.2rem; margin-bottom: 0.5rem; display: inline-block; margin-right: 15px; }
    
    .status-badge {
      display: inline-block;
      padding: 4px 10px;
      border-radius: var(--radius-full);
      font-size: 0.75rem;
      font-weight: 600;
    }
    .verified { background: rgba(46, 204, 113, 0.2); color: #2ecc71; }
    .pending { background: rgba(241, 196, 15, 0.2); color: #f1c40f; }
    .rejected { background: rgba(231, 76, 60, 0.2); color: #e74c3c; }
    .rejection-note { color: var(--danger); font-size: 0.85rem; margin: 6px 0; }
    .text-sm { font-size: 0.875rem; }
    .mb-4 { margin-bottom: 1.5rem; }
    .mt-2 { margin-top: 0.5rem; }
    .mt-5 { margin-top: 2rem; }
    .actions-center { text-align: center; }

    .file-input-wrapper {
      display: flex; gap: 15px; align-items: center; margin-top: 15px; flex-wrap: wrap;
    }
    input[type=file] {
      background: var(--bg-elevated);
      color: var(--text-primary);
      padding: 10px;
      border-radius: var(--radius-sm);
      border: 1px dashed var(--glass-border);
      flex: 1;
    }
  `]
})
export class KycComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);
  api = inject(ApiService);
  toast = inject(ToastService);
  auth = inject(AuthService);
  router = inject(Router);

  user = this.auth.currentUser;
  aadhaarDoc: KycDocument | null = null;
  dlDoc: KycDocument | null = null;

  aadhaarFile: File | null = null;
  dlFile: File | null = null;

  uploadingAadhaar = false;
  uploadingDl = false;

  get aadhaarStatus(): string {
    if (this.user?.aadhaarVerified) return 'VERIFIED';
    return this.aadhaarDoc?.status ?? 'NOT_UPLOADED';
  }

  get dlStatus(): string {
    if (this.user?.dlVerified) return 'VERIFIED';
    return this.dlDoc?.status ?? 'NOT_UPLOADED';
  }

  get aadhaarLocked(): boolean {
    return this.aadhaarStatus === 'VERIFIED' || this.aadhaarStatus === 'PENDING';
  }

  get dlLocked(): boolean {
    return this.dlStatus === 'VERIFIED' || this.dlStatus === 'PENDING';
  }

  ngOnInit(): void {
    this.loadKycState();
  }

  loadKycState(): void {
    forkJoin({
      profile: this.api.getMe().pipe(catchError(() => of(null))),
      docs: this.api.getMyKyc().pipe(catchError(() => of([] as KycDocument[])))
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(({ profile, docs }) => {
        if (profile) {
          this.user = profile;
          this.auth.syncCurrentUser(profile);
        }
        const sorted = [...docs].sort((a, b) => a.id - b.id);
        this.aadhaarDoc = [...sorted].reverse().find(d => d.docType === 'AADHAAR') ?? null;
        this.dlDoc = [...sorted].reverse().find(d => d.docType === 'DRIVING_LICENSE' || d.docType === 'DL') ?? null;
      });
  }

  statusLabel(status: string): string {
    switch (status) {
      case 'VERIFIED': return 'Verified';
      case 'PENDING': return 'Pending Admin Review';
      case 'REJECTED': return 'Rejected — Re-upload Required';
      default: return 'Not Uploaded';
    }
  }

  onFileSelected(event: any, type: 'aadhaar' | 'dl') {
    const file = event.target.files[0];
    if (file) {
      if (type === 'aadhaar') this.aadhaarFile = file;
      else this.dlFile = file;
    }
  }

  upload(type: 'aadhaar' | 'dl') {
    const file = type === 'aadhaar' ? this.aadhaarFile : this.dlFile;
    if (!file) return;

    if (type === 'aadhaar') this.uploadingAadhaar = true;
    else this.uploadingDl = true;

    this.api.uploadKycDocument(type, file).subscribe({
      next: () => {
        this.toast.show(`${type === 'aadhaar' ? 'Aadhaar' : 'Driving License'} submitted successfully. Pending admin review.`, 'success');
        if (type === 'aadhaar') {
          this.uploadingAadhaar = false;
          this.aadhaarFile = null;
        } else {
          this.uploadingDl = false;
          this.dlFile = null;
        }
        this.loadKycState();
      },
      error: (err) => {
        console.error(err);
        if (type === 'aadhaar') this.uploadingAadhaar = false;
        else this.uploadingDl = false;
      }
    });
  }
}
