import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../../environments/environment';

interface AdminStats {
  totalUsers: number;
  totalOwners: number;
  totalRenters: number;
  totalBookings: number;
  activeBookings: number;
  totalRevenue: number;
  activeSos: number;
  disputesOpen: number;
}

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
            <p class="subtitle">Platform overview and management</p>
          </div>
          <div class="admin-badge">ADMIN</div>
        </div>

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
            <div>
              <strong>{{ stats.activeSos }} Active SOS Event{{ stats.activeSos > 1 ? 's' : '' }}</strong>
              <p>Immediate attention required. Check tracking module.</p>
            </div>
          </div>
        </div>

        <!-- Platform Sections -->
        <div class="admin-sections">

          <!-- Users Section -->
          <div class="admin-section card animate-fade-up">
            <h3>👥 User Management</h3>
            <div class="section-stats">
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalUsers ?? '...' }}</span>
                <span class="mini-label">Total</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalOwners ?? '...' }}</span>
                <span class="mini-label">Owners</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalRenters ?? '...' }}</span>
                <span class="mini-label">Renters</span>
              </div>
            </div>
            <div class="section-actions">
              <button class="btn btn-ghost btn-sm">View Users</button>
              <button class="btn btn-ghost btn-sm">Pending KYC</button>
            </div>
          </div>

          <!-- Bookings Section -->
          <div class="admin-section card animate-fade-up">
            <h3>📋 Bookings</h3>
            <div class="section-stats">
              <div class="mini-stat">
                <span class="mini-value">{{ stats?.totalBookings ?? '...' }}</span>
                <span class="mini-label">Total</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value success">{{ stats?.activeBookings ?? '...' }}</span>
                <span class="mini-label">Active</span>
              </div>
              <div class="mini-stat">
                <span class="mini-value danger">{{ stats?.disputesOpen ?? '...' }}</span>
                <span class="mini-label">Disputes</span>
              </div>
            </div>
            <div class="section-actions">
              <button class="btn btn-ghost btn-sm">All Bookings</button>
              <button class="btn btn-accent btn-sm" *ngIf="(stats?.disputesOpen ?? 0) > 0">
                ⚠️ Open Disputes
              </button>
            </div>
          </div>

          <!-- Revenue Section -->
          <div class="admin-section card animate-fade-up">
            <h3>💰 Revenue</h3>
            <div class="revenue-highlight">
              <span class="revenue-val">₹{{ stats?.totalRevenue | number:'1.0-0' }}</span>
              <small>Total Platform Earnings</small>
            </div>
            <div class="section-actions">
              <button class="btn btn-ghost btn-sm">Payout Queue</button>
              <button class="btn btn-ghost btn-sm">Analytics</button>
            </div>
          </div>

        </div>

        <!-- Recent Activity Feed -->
        <div class="activity-section card animate-fade-up">
          <h3>📡 Recent Activity</h3>
          <div class="activity-list">
            <div *ngFor="let a of activityFeed" class="activity-row">
              <span class="activity-icon">{{ a.icon }}</span>
              <div class="activity-info">
                <p>{{ a.message }}</p>
                <small>{{ a.time }}</small>
              </div>
              <span class="activity-badge" [class]="a.type">{{ a.type }}</span>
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
    .admin-badge {
      background: linear-gradient(135deg, var(--accent), #FF1744);
      color: #fff; padding: 6px 16px; border-radius: var(--radius-full);
      font-size: 0.75rem; font-weight: 800; letter-spacing: 0.08em;
    }

    /* KPI Grid */
    .kpi-grid {
      display: grid; grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
      gap: 16px; margin-bottom: 32px;
    }
    .kpi-card { text-align: center; padding: 24px 16px; }
    .kpi-icon { font-size: 1.8rem; margin-bottom: 8px; }
    .kpi-value { font-size: 1.8rem; font-weight: 800; color: var(--primary-light); margin-bottom: 4px; }
    .kpi-value.danger { color: var(--danger); }
    .kpi-label { font-size: 0.75rem; color: var(--text-secondary); }

    /* SOS Alert */
    .sos-alert {
      background: linear-gradient(135deg, rgba(231,76,60,0.15), rgba(255,23,68,0.1));
      border: 1px solid rgba(231,76,60,0.4); border-radius: var(--radius-lg);
      padding: 20px 24px; margin-bottom: 32px; animation: pulse-glow 1.5s infinite;
    }
    .sos-alert-inner { display: flex; align-items: center; gap: 16px; }
    .sos-alert-inner > span { font-size: 2.5rem; }
    .sos-alert-inner strong { font-size: 1rem; color: var(--danger); display: block; }
    .sos-alert-inner p { font-size: 0.875rem; color: var(--text-secondary); margin-top: 2px; }

    /* Admin Sections */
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

    /* Activity Feed */
    .activity-section { padding: 24px; }
    .activity-section h3 { font-size: 0.95rem; margin-bottom: 20px; }
    .activity-list { display: flex; flex-direction: column; gap: 12px; }
    .activity-row {
      display: flex; align-items: center; gap: 14px;
      padding: 12px; border-radius: var(--radius-md); background: var(--bg-elevated);
    }
    .activity-icon { font-size: 1.4rem; flex-shrink: 0; }
    .activity-info { flex: 1; }
    .activity-info p { font-size: 0.875rem; margin-bottom: 2px; }
    .activity-info small { font-size: 0.75rem; color: var(--text-muted); }
    .activity-badge {
      font-size: 0.7rem; font-weight: 600; padding: 3px 10px;
      border-radius: var(--radius-full); text-transform: uppercase;
    }
    .activity-badge.booking { background: rgba(52,152,219,0.2); color: var(--info); }
    .activity-badge.sos { background: rgba(231,76,60,0.2); color: var(--danger); }
    .activity-badge.kyc { background: rgba(46,204,113,0.2); color: var(--success); }
    .activity-badge.dispute { background: rgba(255,107,107,0.2); color: var(--accent); }
  `]
})
export class AdminDashboardComponent implements OnInit {
  stats: AdminStats | null = null;

  kpis = [
    { icon: '👥', value: '...', label: 'Total Users', danger: false },
    { icon: '📋', value: '...', label: 'Total Bookings', danger: false },
    { icon: '🟢', value: '...', label: 'Active Rides', danger: false },
    { icon: '💰', value: '...', label: 'Revenue (₹)', danger: false },
    { icon: '🆘', value: '...', label: 'Active SOS', danger: true },
    { icon: '⚠️', value: '...', label: 'Open Disputes', danger: true }
  ];

  activityFeed = [
    { icon: '📋', message: 'New booking RNT-A1B2C3 confirmed', time: '2 min ago', type: 'booking' },
    { icon: '🆘', message: 'SOS triggered by Ravi on booking RNT-X9Y8Z7', time: '15 min ago', type: 'sos' },
    { icon: '✅', message: 'KYC verified for Priya Sharma', time: '32 min ago', type: 'kyc' },
    { icon: '⚠️', message: 'Dispute raised for booking RNT-D4E5F6', time: '1 hr ago', type: 'dispute' }
  ];

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.http.get<AdminStats>(`${environment.apiUrl}/admin/stats`).subscribe({
      next: (stats) => {
        this.stats = stats;
        this.kpis[0].value = String(stats.totalUsers);
        this.kpis[1].value = String(stats.totalBookings);
        this.kpis[2].value = String(stats.activeBookings);
        this.kpis[3].value = '₹' + (stats.totalRevenue / 1000).toFixed(1) + 'K';
        this.kpis[4].value = String(stats.activeSos);
        this.kpis[5].value = String(stats.disputesOpen);
      },
      error: () => {
        // Mock data for demo
        this.kpis[0].value = '1,240';
        this.kpis[1].value = '3,876';
        this.kpis[2].value = '42';
        this.kpis[3].value = '₹4.2L';
        this.kpis[4].value = '1';
        this.kpis[5].value = '5';
      }
    });
  }
}
