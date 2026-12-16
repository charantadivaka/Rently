import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { DomSanitizer, SafeResourceUrl } from '@angular/platform-browser';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, of } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiService } from '../../../core/services/api.service';
import { ToastService } from '../../../core/services/toast.service';
import { DisputeResponse, SosEvent } from '../../../core/models/models';

interface AdminStats {
  totalUsers: number;
  totalOwners: number;
  totalRenters: number;
  totalBookings: number;
  activeBookings: number;
  totalRevenue: number;
  activeSos: number;
  disputesOpen: number;
  pendingKyc?: number;
}

interface PendingKycItem {
  id: number;
  userId: number;
  userName: string;
  userEmail: string;
  docType: string;
  docUrl: string;
  status: string;
  createdAt: string;
}

type AdminTab = 'kyc' | 'disputes' | 'sos';

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="admin-page">
      <div class="container">

        <div class="page-header animate-fade-up">
          <div>
            <h1>⚡ Admin Dashboard</h1>
            <p class="subtitle">Platform overview, KYC review, disputes, and live SOS response</p>
          </div>
          <div class="header-actions">
            <button class="btn btn-ghost btn-sm" (click)="loadAll()" [disabled]="loading">
              {{ loading ? 'Refreshing...' : '↻ Refresh' }}
            </button>
            <div class="admin-badge">ADMIN</div>
          </div>
        </div>

        <div class="error-banner" *ngIf="loadError">{{ loadError }}</div>

        <!-- KPI Grid -->
        <div class="kpi-grid animate-fade-up">
          <div class="kpi-card card" *ngFor="let kpi of kpis">
            <div class="kpi-icon">{{ kpi.icon }}</div>
            <div class="kpi-value" [class.danger]="kpi.danger">{{ kpi.value }}</div>
            <div class="kpi-label">{{ kpi.label }}</div>
          </div>
        </div>

        <!-- Active SOS Alert -->
        <div class="sos-alert animate-fade-up" *ngIf="stats && stats.activeSos > 0">
          <div class="sos-alert-inner">
            <span>🆘</span>
            <div style="flex:1">
              <strong>{{ stats.activeSos }} Active SOS Event{{ stats.activeSos > 1 ? 's' : '' }}</strong>
              <p>Immediate attention required. Review coordinates and dispatch assistance below.</p>
            </div>
            <button class="btn btn-accent btn-sm" (click)="activeTab = 'sos'">View SOS Events</button>
          </div>
        </div>

        <!-- Platform Sections -->
        <div class="admin-sections">

          <!-- Users Section -->
          <div class="admin-section card animate-fade-up">
            <h3>👥 User & KYC Management</h3>
            <div class="section-stats">
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalUsers ?? '—' }}</span>
                <span class="mini-label">Total</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalOwners ?? '—' }}</span>
                <span class="mini-label">Owners</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalRenters ?? '—' }}</span>
                <span class="mini-label">Renters</span>
              </div>
            </div>
            <div class="section-actions">
              <button class="btn btn-primary btn-sm" (click)="activeTab = 'kyc'">
                🪪 Pending KYC ({{ pendingKyc.length }})
              </button>
            </div>
          </div>

          <!-- Bookings Section -->
          <div class="admin-section card animate-fade-up">
            <h3>📋 Bookings & Disputes</h3>
            <div class="section-stats">
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalBookings ?? '—' }}</span>
                <span class="mini-label">Total</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value success">{{ stats?.activeBookings ?? '—' }}</span>
                <span class="mini-label">Active</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value danger">{{ stats?.disputesOpen ?? '—' }}</span>
                <span class="mini-label">Disputes</span>
              </div>
            </div>
            <div class="section-actions">
              <button class="btn btn-ghost btn-sm" (click)="activeTab = 'disputes'">
                ⚠️ Open Disputes ({{ pendingDisputes.length }})
              </button>
            </div>
          </div>

          <!-- Revenue Section -->
          <div class="admin-section card animate-fade-up">
            <h3>💰 Platform Revenue</h3>
            <div class="revenue-highlight">
              <span class="revenue-val">₹{{ (stats?.totalRevenue ?? 0) | number:'1.0-0' }}</span>
              <small>Total Platform Fee Earnings</small>
            </div>
            <div class="section-actions">
              <button class="btn btn-ghost btn-sm" (click)="activeTab = 'sos'">
                🆘 Active SOS ({{ activeSosEvents.length }})
              </button>
            </div>
          </div>

        </div>

        <!-- Management Queue Tabs -->
        <div class="queue-section card animate-fade-up">
          <div class="queue-tabs">
            <button class="tab-btn" [class.active]="activeTab === 'kyc'" (click)="activeTab = 'kyc'">
              🪪 Pending KYC ({{ pendingKyc.length }})
            </button>
            <button class="tab-btn" [class.active]="activeTab === 'disputes'" (click)="activeTab = 'disputes'">
              ⚠️ Open Disputes ({{ pendingDisputes.length }})
            </button>
            <button class="tab-btn" [class.active]="activeTab === 'sos'" (click)="activeTab = 'sos'">
              🆘 Active SOS ({{ activeSosEvents.length }})
            </button>
          </div>

          <!-- KYC Queue -->
          <div *ngIf="activeTab === 'kyc'" class="queue-list">
            <div *ngIf="pendingKyc.length === 0" class="empty-queue">
              ✅ No pending KYC verification requests.
            </div>
            <div *ngFor="let kyc of pendingKyc" class="queue-row">
              <div class="queue-info">
                <strong>{{ kyc.userName }} ({{ kyc.userEmail }})</strong>
                <p>Document: <span class="badge">{{ kyc.docType }}</span> · Submitted {{ kyc.createdAt | date:'MMM d, h:mm a' }}</p>
              </div>
              <div class="queue-actions">
                <button class="btn btn-ghost btn-sm"
                        *ngIf="kyc.docUrl"
                        [disabled]="loadingDocId === kyc.id"
                        (click)="previewKycDocument(kyc)">
                  {{ loadingDocId === kyc.id ? 'Loading...' : '👁️ View Doc' }}
                </button>
                <button class="btn btn-primary btn-sm"
                        [disabled]="busyId === kyc.id"
                        (click)="reviewKyc(kyc.id, true)">
                  ✅ Approve
                </button>
                <button class="btn btn-ghost btn-sm danger-btn"
                        [disabled]="busyId === kyc.id"
                        (click)="reviewKyc(kyc.id, false)">
                  ✕ Reject
                </button>
              </div>
            </div>
          </div>

          <!-- Disputes Queue -->
          <div *ngIf="activeTab === 'disputes'" class="queue-list">
            <div *ngIf="pendingDisputes.length === 0" class="empty-queue">
              ✅ No open disputes requiring action.
            </div>
            <div *ngFor="let d of pendingDisputes" class="queue-row">
              <div class="queue-info">
                <strong>{{ d.booking.bookingCode }} · {{ d.reason }}</strong>
                <p>Raised by {{ d.raisedBy.name }} ({{ d.raisedBy.email }}) — {{ d.description }}</p>
              </div>
              <div class="queue-actions">
                <button class="btn btn-primary btn-sm"
                        [disabled]="busyId === d.id"
                        (click)="resolveDispute(d.id)">
                  ✅ Resolve
                </button>
              </div>
            </div>
          </div>

          <!-- SOS Queue -->
          <div *ngIf="activeTab === 'sos'" class="queue-list">
            <div *ngIf="activeSosEvents.length === 0" class="empty-queue">
              🟢 No active SOS emergencies.
            </div>
            <div *ngFor="let s of activeSosEvents" class="queue-row sos-row">
              <div class="queue-info">
                <strong>🆘 Booking #{{ s.bookingId }} · Triggered by {{ s.triggeredBy }}</strong>
                <p>Coords: {{ s.lat }}, {{ s.lng }}</p>
              </div>
              <div class="queue-actions">
                <a [href]="'https://maps.google.com/?q=' + s.lat + ',' + s.lng"
                   target="_blank" rel="noopener noreferrer"
                   class="btn btn-ghost btn-sm">
                  🗺️ Map
                </a>
                <button class="btn btn-accent btn-sm"
                        [disabled]="busyId === s.id"
                        (click)="resolveSos(s.id)">
                  ✅ Mark Resolved
                </button>
              </div>
            </div>
          </div>
        </div>

        <!-- KYC Document Preview Modal -->
        <div class="doc-modal-backdrop" *ngIf="previewDoc" (click)="closeDocPreview()">
          <div class="doc-modal card" (click)="$event.stopPropagation()">
            <div class="doc-modal-header">
              <div>
                <strong>{{ previewDoc.kyc.userName }} — {{ previewDoc.kyc.docType }}</strong>
                <small>{{ previewDoc.kyc.userEmail }}</small>
              </div>
              <button class="btn btn-ghost btn-sm" (click)="closeDocPreview()">✕ Close</button>
            </div>
            <div class="doc-modal-body">
              <img *ngIf="!previewDoc.isPdf" [src]="previewDoc.safeUrl" [alt]="previewDoc.kyc.docType" class="doc-preview-img" />
              <iframe *ngIf="previewDoc.isPdf" [src]="previewDoc.safeUrl" class="doc-preview-frame" title="KYC Document Preview"></iframe>
            </div>
          </div>
        </div>

      </div>
    </div>
  `,
  styles: [`
    .admin-page { padding: 40px 0 80px; min-height: 100vh; }

    .page-header {
      display: flex; justify-content: space-between; align-items: flex-start;
      margin-bottom: 36px; gap: 20px; flex-wrap: wrap;
    }
    .page-header h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin-bottom: 6px; }
    .subtitle { color: var(--text-secondary); }
    .header-actions { display: flex; align-items: center; gap: 12px; }
    .admin-badge {
      background: linear-gradient(135deg, var(--accent), #FF1744);
      color: #fff; padding: 6px 16px; border-radius: var(--radius-full);
      font-size: 0.75rem; font-weight: 800; letter-spacing: 0.08em;
    }

    .error-banner {
      background: rgba(231,76,60,0.12); border: 1px solid rgba(231,76,60,0.4);
      color: var(--danger); border-radius: var(--radius-md); padding: 14px 18px; margin-bottom: 24px;
    }

    .kpi-grid {
      display: grid; grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
      gap: 16px; margin-bottom: 32px;
    }
    .kpi-card { text-align: center; padding: 24px 16px; }
    .kpi-icon { font-size: 1.8rem; margin-bottom: 8px; }
    .kpi-value { font-size: 1.8rem; font-weight: 800; color: var(--primary-light); margin-bottom: 4px; }
    .kpi-value.danger { color: var(--danger); }
    .kpi-label { font-size: 0.75rem; color: var(--text-secondary); }

    .sos-alert {
      background: linear-gradient(135deg, rgba(231,76,60,0.15), rgba(255,23,68,0.1));
      border: 1px solid rgba(231,76,60,0.4); border-radius: var(--radius-lg);
      padding: 20px 24px; margin-bottom: 32px; animation: pulse-glow 1.5s infinite;
    }
    .sos-alert-inner { display: flex; align-items: center; gap: 16px; flex-wrap: wrap; }
    .sos-alert-inner > span { font-size: 2.5rem; }
    .sos-alert-inner strong { font-size: 1rem; color: var(--danger); display: block; }
    .sos-alert-inner p { font-size: 0.875rem; color: var(--text-secondary); margin-top: 2px; }

    .admin-sections { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 20px; margin-bottom: 32px; }
    .admin-section { padding: 24px; }
    .admin-section h3 { font-size: 0.95rem; margin-bottom: 16px; }
    .section-stats { display: flex; gap: 24px; margin-bottom: 20px; }
    .mini-stat { text-align: center; }
    .mini-value { display: block; font-size: 1.4rem; font-weight: 800; color: var(--primary-light); }
    .mini-value.success { color: var(--success); }
    .mini-value.danger { color: var(--danger); }
    .mini-label { font-size: 0.72rem; color: var(--text-secondary); }
    .section-actions { display: flex; gap: 8px; flex-wrap: wrap; }

    .revenue-highlight { text-align: center; margin-bottom: 20px; }
    .revenue-val { font-size: 2.2rem; font-weight: 800; color: var(--success); display: block; margin-bottom: 4px; }
    .revenue-highlight small { font-size: 0.8rem; color: var(--text-secondary); }

    .queue-section { padding: 24px; }
    .queue-tabs { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 20px; }
    .tab-btn {
      padding: 8px 16px; border-radius: var(--radius-full);
      background: var(--bg-elevated); border: 1px solid var(--glass-border);
      color: var(--text-secondary); font-size: 0.85rem; cursor: pointer;
    }
    .tab-btn.active, .tab-btn:hover { background: var(--primary); border-color: var(--primary); color: #fff; }
    .queue-list { display: flex; flex-direction: column; gap: 12px; }
    .queue-row {
      display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap;
      padding: 14px 16px; border-radius: var(--radius-md); background: var(--bg-elevated);
    }
    .sos-row { border: 1px solid rgba(231,76,60,0.4); }
    .queue-info strong { display: block; font-size: 0.92rem; margin-bottom: 4px; }
    .queue-info p { font-size: 0.82rem; color: var(--text-secondary); margin: 0; }
    .queue-actions { display: flex; gap: 8px; flex-wrap: wrap; }
    .empty-queue { padding: 28px; text-align: center; color: var(--text-secondary); }
    .danger-btn:hover { color: var(--danger); border-color: var(--danger); }

    .doc-modal-backdrop {
      position: fixed; inset: 0; z-index: 1000;
      background: rgba(0, 0, 0, 0.72);
      display: flex; align-items: center; justify-content: center;
      padding: 20px;
    }
    .doc-modal {
      width: 100%; max-width: 780px; max-height: 90vh;
      display: flex; flex-direction: column; padding: 20px; gap: 16px;
    }
    .doc-modal-header {
      display: flex; justify-content: space-between; align-items: center; gap: 12px;
    }
    .doc-modal-header small { display: block; color: var(--text-secondary); font-size: 0.8rem; }
    .doc-modal-body {
      overflow: auto; display: flex; justify-content: center; align-items: center;
      background: var(--bg-elevated); border-radius: var(--radius-md); padding: 12px; min-height: 300px;
    }
    .doc-preview-img { max-width: 100%; max-height: 70vh; border-radius: var(--radius-sm); object-fit: contain; }
    .doc-preview-frame { width: 100%; height: 70vh; border: none; border-radius: var(--radius-sm); }
  `]
})
export class AdminDashboardComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);

  stats: AdminStats | null = null;
  pendingKyc: PendingKycItem[] = [];
  pendingDisputes: DisputeResponse[] = [];
  activeSosEvents: SosEvent[] = [];
  activeTab: AdminTab = 'kyc';
  loading = true;
  loadError = '';
  busyId: number | null = null;
  loadingDocId: number | null = null;
  previewDoc: { kyc: PendingKycItem; safeUrl: SafeResourceUrl; objectUrl: string; isPdf: boolean } | null = null;

  kpis = [
    { icon: '👥', value: '—', label: 'Total Users', danger: false },
    { icon: '📋', value: '—', label: 'Total Bookings', danger: false },
    { icon: '🟢', value: '—', label: 'Active Rides', danger: false },
    { icon: '💰', value: '₹—', label: 'Revenue (₹)', danger: false },
    { icon: '🆘', value: '—', label: 'Active SOS', danger: true },
    { icon: '⚠️', value: '—', label: 'Open Disputes', danger: true }
  ];

  constructor(
    private http: HttpClient,
    private api: ApiService,
    private sanitizer: DomSanitizer,
    private toast: ToastService
  ) {
    this.destroyRef.onDestroy(() => this.closeDocPreview());
  }

  ngOnInit(): void {
    this.loadAll();
  }

  loadAll(): void {
    this.loading = true;
    this.loadError = '';

    forkJoin({
      stats: this.http.get<AdminStats>(`${environment.apiUrl}/admin/stats`),
      kyc: this.http.get<PendingKycItem[]>(`${environment.apiUrl}/admin/kyc/pending`).pipe(catchError(() => of([]))),
      disputes: this.http.get<DisputeResponse[]>(`${environment.apiUrl}/admin/disputes?status=PENDING`).pipe(catchError(() => of([]))),
      sos: this.http.get<SosEvent[]>(`${environment.apiUrl}/admin/sos/active`).pipe(catchError(() => of([])))
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: ({ stats, kyc, disputes, sos }) => {
          this.stats = stats;
          this.pendingKyc = kyc;
          this.pendingDisputes = disputes;
          this.activeSosEvents = sos;

          this.kpis[0].value = String(stats.totalUsers);
          this.kpis[1].value = String(stats.totalBookings);
          this.kpis[2].value = String(stats.activeBookings);
          this.kpis[3].value = stats.totalRevenue >= 1000
            ? '₹' + (stats.totalRevenue / 1000).toFixed(1) + 'K'
            : '₹' + Number(stats.totalRevenue ?? 0).toFixed(0);
          this.kpis[4].value = String(stats.activeSos);
          this.kpis[5].value = String(stats.disputesOpen);
          this.loading = false;
        },
        error: () => {
          this.loading = false;
          this.loadError = 'Failed to load live admin telemetry from the server.';
        }
      });
  }

  previewKycDocument(kyc: PendingKycItem): void {
    this.closeDocPreview();
    this.loadingDocId = kyc.id;
    this.api.getKycFile(kyc.docUrl)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: blob => {
          this.loadingDocId = null;
          const lower = kyc.docUrl.toLowerCase();
          const isPdf = lower.endsWith('.pdf') || blob.type === 'application/pdf';
          const inferredType = isPdf
            ? 'application/pdf'
            : lower.endsWith('.png')
              ? 'image/png'
              : lower.endsWith('.webp')
                ? 'image/webp'
                : 'image/jpeg';
          const typedBlob = blob.type && blob.type !== 'application/octet-stream'
            ? blob
            : new Blob([blob], { type: inferredType });
          const objectUrl = URL.createObjectURL(typedBlob);
          this.previewDoc = {
            kyc,
            safeUrl: this.sanitizer.bypassSecurityTrustResourceUrl(objectUrl),
            objectUrl,
            isPdf
          };
        },
        error: () => {
          this.loadingDocId = null;
          this.toast.show('Could not load KYC document preview.', 'error');
        }
      });
  }

  closeDocPreview(): void {
    if (this.previewDoc?.objectUrl) {
      URL.revokeObjectURL(this.previewDoc.objectUrl);
    }
    this.previewDoc = null;
  }

  reviewKyc(id: number, approved: boolean): void {
    let rejectionReason: string | undefined;
    if (!approved) {
      const reason = prompt('Enter reason for rejecting this KYC document:');
      if (!reason || !reason.trim()) {
        return;
      }
      rejectionReason = reason.trim();
    }

    this.busyId = id;
    this.http.put(`${environment.apiUrl}/admin/kyc/${id}/review`, { approved, rejectionReason }).subscribe({
      next: () => {
        this.busyId = null;
        this.toast.show(approved ? 'KYC verified successfully.' : 'KYC rejected.', approved ? 'success' : 'info');
        this.loadAll();
      },
      error: () => {
        this.busyId = null;
      }
    });
  }

  resolveDispute(id: number): void {
    const resolution = prompt('Enter admin resolution notes for this dispute:');
    if (!resolution || !resolution.trim()) {
      return;
    }

    this.busyId = id;
    this.http.put(`${environment.apiUrl}/disputes/${id}/resolve`, { resolution: resolution.trim() }).subscribe({
      next: () => {
        this.busyId = null;
        this.toast.show('Dispute resolved.', 'success');
        this.loadAll();
      },
      error: () => {
        this.busyId = null;
      }
    });
  }

  resolveSos(sosId: number): void {
    if (!confirm('Mark this SOS emergency as resolved?')) return;
    this.busyId = sosId;
    this.http.put(`${environment.apiUrl}/tracking/sos/${sosId}/resolve`, {}).subscribe({
      next: () => {
        this.busyId = null;
        this.toast.show('SOS event marked resolved.', 'success');
        this.loadAll();
      },
      error: () => {
        this.busyId = null;
      }
    });
  }
}
