import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterOutlet, RouterLink, RouterLinkActive, Router, NavigationEnd } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AuthService } from './core/services/auth.service';
import { WebSocketService } from './core/services/websocket.service';
import { User } from './core/models/models';
import { ToastComponent } from './shared/components/toast/toast.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, CommonModule, ToastComponent],
  template: `
    <nav class="navbar" *ngIf="!isAuthPage">
      <div class="container flex-between">
        <a routerLink="/" class="navbar-brand">
          <span class="brand-icon">🏍️</span>
          <span class="brand-name">Rently</span>
        </a>

        <!-- Hamburger Menu Toggle (Mobile Only) -->
        <button class="mobile-menu-btn" (click)="toggleMobileMenu()" *ngIf="!isAuthPage">
          ☰
        </button>

        <div class="nav-links" [class.mobile-open]="mobileMenuOpen">
          <a routerLink="/vehicles" routerLinkActive="active" class="nav-link" (click)="closeMobileMenu()">Explore</a>
          <a *ngIf="currentUser" routerLink="/dashboard" routerLinkActive="active" class="nav-link" (click)="closeMobileMenu()">Dashboard</a>
          <a *ngIf="currentUser" routerLink="/chat" routerLinkActive="active" class="nav-link" (click)="closeMobileMenu()">💬 Chat</a>
          <a *ngIf="currentUser" routerLink="/disputes" routerLinkActive="active" class="nav-link" (click)="closeMobileMenu()">⚖️ Disputes</a>
          <a *ngIf="isOwner" routerLink="/owner/dashboard" routerLinkActive="active" class="nav-link" (click)="closeMobileMenu()">My Vehicles</a>
          <a *ngIf="isAdmin" routerLink="/admin/dashboard" class="nav-link" (click)="closeMobileMenu()">⚡ Admin</a>
          
          <!-- Mobile Actions -->
          <div class="mobile-actions" *ngIf="mobileMenuOpen">
            <hr class="divider" />
            <ng-container *ngIf="!currentUser">
              <a routerLink="/auth/login" class="btn btn-ghost btn-sm" (click)="closeMobileMenu()">Login</a>
              <a routerLink="/auth/register" class="btn btn-primary btn-sm" (click)="closeMobileMenu()">Get Started</a>
            </ng-container>
            <ng-container *ngIf="currentUser">
              <a routerLink="/profile" class="nav-link" (click)="closeMobileMenu()">👤 Profile</a>
              <a routerLink="/bookings" class="nav-link" (click)="closeMobileMenu()">📋 My Rentals</a>
              <a routerLink="/disputes" class="nav-link" (click)="closeMobileMenu()">⚖️ My Disputes</a>
              <a *ngIf="isOwner" routerLink="/owner/list-vehicle" class="nav-link" (click)="closeMobileMenu()">➕ List Vehicle</a>
              <button (click)="logout(); closeMobileMenu()" class="nav-link text-danger w-full text-left bg-transparent border-none">🚪 Logout</button>
            </ng-container>
          </div>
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
                <a routerLink="/profile" class="dropdown-item">👤 Profile</a>
                <a routerLink="/bookings" class="dropdown-item">📋 My Rentals</a>
                <a routerLink="/disputes" class="dropdown-item">⚖️ My Disputes</a>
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

    <app-toast></app-toast>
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

    .mobile-menu-btn { display: none; }
    .mobile-actions { display: none; }
    .w-full { width: 100%; }
    .text-left { text-align: left; }
    .bg-transparent { background: transparent; }
    .border-none { border: none; }
    .text-danger { color: var(--danger); font-size: 0.9rem; font-weight: 500; cursor: pointer; padding: 8px 16px; }

    @media (max-width: 768px) {
      .mobile-menu-btn {
        display: block;
        background: none; border: none;
        color: var(--text-primary);
        font-size: 1.5rem;
        cursor: pointer;
      }
      
      .nav-links {
        display: none;
        position: absolute;
        top: 100%;
        left: 0; right: 0;
        background: var(--bg-card);
        flex-direction: column;
        padding: 15px;
        box-shadow: 0 4px 12px rgba(0,0,0,0.2);
        border-bottom: 1px solid var(--glass-border);
      }
      .nav-links.mobile-open { display: flex; }
      
      .mobile-actions { display: flex; flex-direction: column; gap: 8px; margin-top: 10px; }
      .nav-actions { display: none; } /* Hide desktop user menu on mobile */
    }
  `]
})
export class AppComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);

  currentUser: User | null = null;
  mobileMenuOpen = false;

  get isOwner(): boolean { return ['OWNER', 'BOTH', 'ADMIN'].includes(this.currentUser?.role ?? ''); }
  get isAdmin(): boolean { return this.currentUser?.role === 'ADMIN'; }
  isAuthPage = false;

  constructor(
    private auth: AuthService,
    private ws: WebSocketService,
    private router: Router
  ) {
    this.router.events
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(event => {
        if (event instanceof NavigationEnd) {
          this.isAuthPage = event.urlAfterRedirects.startsWith('/auth');
        }
      });
  }

  ngOnInit(): void {
    this.auth.currentUser$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(user => {
        this.currentUser = user;
        if (user && this.auth.token) {
          this.ws.connect(this.auth.token);
        }
      });
  }

  toggleMobileMenu(): void {
    this.mobileMenuOpen = !this.mobileMenuOpen;
  }
  
  closeMobileMenu(): void {
    this.mobileMenuOpen = false;
  }

  logout(): void { this.auth.logout(); }
}
