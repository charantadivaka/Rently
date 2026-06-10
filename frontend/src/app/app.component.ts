import { Component, OnInit } from '@angular/core';
import { RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from './core/services/auth.service';
import { WebSocketService } from './core/services/websocket.service';
import { User } from './core/models/models';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, CommonModule],
  template: `
    <nav class="navbar" *ngIf="!isAuthPage">
      <div class="container flex-between">
        <a routerLink="/" class="navbar-brand">
          <span class="brand-icon">🏍️</span>
          <span class="brand-name">Rently</span>
        </a>

        <div class="nav-links">
          <a routerLink="/vehicles" routerLinkActive="active" class="nav-link">Explore</a>
          <a *ngIf="currentUser" routerLink="/dashboard" routerLinkActive="active" class="nav-link">Dashboard</a>
          <a *ngIf="currentUser" routerLink="/chat" routerLinkActive="active" class="nav-link">
            💬 Chat
          </a>
          <a *ngIf="isOwner" routerLink="/owner/dashboard" routerLinkActive="active" class="nav-link">My Vehicles</a>
          <a *ngIf="isAdmin" routerLink="/admin/dashboard" class="nav-link">⚡ Admin</a>
        </div>

        <div class="nav-actions">
          <ng-container *ngIf="!currentUser">
            <a routerLink="/auth/login" class="btn btn-ghost btn-sm">Login</a>
            <a routerLink="/auth/register" class="btn btn-primary btn-sm">Get Started</a>
          </ng-container>
          <ng-container *ngIf="currentUser">
            <div class="user-menu">
              <div class="user-avatar" [title]="currentUser.name">
                {{ currentUser.name[0].toUpperCase() }}
              </div>
              <div class="user-dropdown">
                <div class="user-info">
                  <strong>{{ currentUser.name }}</strong>
                  <span>{{ currentUser.role }}</span>
                </div>
                <hr class="divider" />
                <a routerLink="/bookings" class="dropdown-item">📋 My Rentals</a>
                <a *ngIf="isOwner" routerLink="/owner/list-vehicle" class="dropdown-item">➕ List Vehicle</a>
                <hr class="divider" />
                <button (click)="logout()" class="dropdown-item danger">🚪 Logout</button>
              </div>
            </div>
          </ng-container>
        </div>
      </div>
    </nav>

    <main class="app-main" [class.no-nav]="isAuthPage">
      <router-outlet />
    </main>
  `,
  styles: [`
    .navbar {
      position: sticky;
      top: 0;
      z-index: 100;
      background: rgba(10, 11, 15, 0.85);
      backdrop-filter: blur(20px);
      border-bottom: 1px solid var(--glass-border);
      padding: 14px 0;
    }

    .navbar-brand {
      display: flex;
      align-items: center;
      gap: 10px;
      text-decoration: none;
      color: var(--text-primary);
    }
    .brand-icon { font-size: 1.6rem; }
    .brand-name {
      font-family: var(--font-heading);
      font-size: 1.4rem;
      font-weight: 700;
      background: linear-gradient(135deg, var(--primary-light), var(--accent));
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }

    .nav-links { display: flex; gap: 8px; }
    .nav-link {
      padding: 8px 16px;
      border-radius: var(--radius-full);
      color: var(--text-secondary);
      font-size: 0.9rem;
      font-weight: 500;
      transition: all var(--transition);
      text-decoration: none;
    }
    .nav-link:hover, .nav-link.active {
      color: var(--text-primary);
      background: var(--glass);
    }

    .nav-actions { display: flex; align-items: center; gap: 12px; }

    .user-menu { position: relative; cursor: pointer; }
    .user-avatar {
      width: 38px; height: 38px;
      border-radius: 50%;
      background: linear-gradient(135deg, var(--primary), var(--accent));
      display: flex; align-items: center; justify-content: center;
      font-weight: 700; font-size: 1rem; color: #fff;
      transition: transform var(--transition);
    }
    .user-avatar:hover { transform: scale(1.05); }

    .user-dropdown {
      display: none;
      position: absolute;
      right: 0; top: calc(100% + 10px);
      background: var(--bg-card);
      border: 1px solid var(--glass-border);
      border-radius: var(--radius-md);
      padding: 8px;
      min-width: 200px;
      box-shadow: var(--shadow-lg);
    }
    .user-menu:hover .user-dropdown { display: block; }

    .user-info {
      padding: 8px 12px;
      display: flex; flex-direction: column; gap: 2px;
    }
    .user-info strong { font-size: 0.9rem; }
    .user-info span { font-size: 0.75rem; color: var(--primary-light); }

    .dropdown-item {
      display: flex; align-items: center; gap: 8px;
      padding: 10px 12px;
      border-radius: var(--radius-sm);
      color: var(--text-secondary);
      font-size: 0.875rem;
      cursor: pointer;
      transition: all var(--transition);
      text-decoration: none;
      background: none; border: none; width: 100%; text-align: left;
    }
    .dropdown-item:hover { background: var(--glass); color: var(--text-primary); }
    .dropdown-item.danger:hover { color: var(--danger); }

    .divider {
      border: none; border-top: 1px solid var(--glass-border); margin: 4px 0;
    }

    .app-main { min-height: calc(100vh - 65px); }
    .app-main.no-nav { min-height: 100vh; }

    @media (max-width: 768px) {
      .nav-links { display: none; }
    }
  `]
})
export class AppComponent implements OnInit {
  currentUser: User | null = null;

  get isOwner(): boolean { return ['OWNER', 'BOTH', 'ADMIN'].includes(this.currentUser?.role ?? ''); }
  get isAdmin(): boolean { return this.currentUser?.role === 'ADMIN'; }
  get isAuthPage(): boolean { return window.location.pathname.startsWith('/auth'); }

  constructor(
    private auth: AuthService,
    private ws: WebSocketService
  ) {}

  ngOnInit(): void {
    this.auth.currentUser$.subscribe(user => {
      this.currentUser = user;
      if (user && this.auth.token) {
        this.ws.connect(this.auth.token);
      }
    });
  }

  logout(): void { this.auth.logout(); }
}
