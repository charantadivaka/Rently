import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { ChatRoom } from '../../core/models/models';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-chat',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="chat-list-page">
      <div class="container">

        <div class="page-header animate-fade-up">
          <div>
            <h1>💬 Messages</h1>
            <p class="subtitle">Your private booking conversations</p>
          </div>
        </div>

        <!-- Loading -->
        <div *ngIf="loading" class="loading-rooms">
          <div *ngFor="let i of [1,2,3,4]" class="skeleton-room card"></div>
        </div>

        <!-- Room List -->
        <div *ngIf="!loading && rooms.length > 0" class="rooms-list animate-fade-up">
          <a *ngFor="let room of rooms"
             [routerLink]="['/chat', room.id]"
             class="room-card card">
            <div class="room-avatar">
              {{ getPartnerName(room)[0] }}
            </div>
            <div class="room-info">
              <div class="room-header">
                <strong>{{ getPartnerName(room) }}</strong>
                <span class="room-booking">{{ room.booking.bookingCode }}</span>
              </div>
              <p class="room-preview">Tap to open chat →</p>
            </div>
            <div class="room-status">
              <span class="online-dot" [class.active]="room.active"></span>
            </div>
          </a>
        </div>

        <!-- Empty -->
        <div *ngIf="!loading && rooms.length === 0" class="empty-state">
          <span>💬</span>
          <h3>No Conversations</h3>
          <p>Book a vehicle to start chatting with an owner, or list your vehicle to receive messages from renters.</p>
          <a routerLink="/vehicles" class="btn btn-primary">Browse Vehicles →</a>
        </div>

      </div>
    </div>
  `,
  styles: [`
    .chat-list-page { padding: 40px 0 80px; min-height: 100vh; }

    .page-header { margin-bottom: 36px; }
    .page-header h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin-bottom: 6px; }
    .subtitle { color: var(--text-secondary); }

    .loading-rooms { display: flex; flex-direction: column; gap: 12px; }
    .skeleton-room { height: 80px; animation: shimmer 1.5s infinite; }
    @keyframes shimmer {
      0% { background-color: var(--bg-card); }
      50% { background-color: var(--bg-elevated); }
      100% { background-color: var(--bg-card); }
    }

    .rooms-list { display: flex; flex-direction: column; gap: 10px; }

    .room-card {
      display: flex; align-items: center; gap: 16px;
      padding: 18px 20px; text-decoration: none; color: var(--text-primary);
      transition: all var(--transition);
    }
    .room-card:hover { border-color: var(--primary); transform: translateX(4px); }

    .room-avatar {
      width: 52px; height: 52px; border-radius: 50%; flex-shrink: 0;
      background: linear-gradient(135deg, var(--primary), var(--accent));
      display: flex; align-items: center; justify-content: center;
      font-weight: 700; font-size: 1.2rem; color: #fff;
    }

    .room-info { flex: 1; min-width: 0; }
    .room-header { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 4px; }
    .room-header strong { font-size: 0.95rem; }
    .room-booking { font-size: 0.75rem; color: var(--primary-light); }
    .room-preview { font-size: 0.825rem; color: var(--text-secondary); }

    .room-status { flex-shrink: 0; }
    .online-dot {
      width: 10px; height: 10px; border-radius: 50%;
      background: var(--text-muted); display: block;
    }
    .online-dot.active { background: var(--success); box-shadow: 0 0 8px var(--success); }

    .empty-state {
      text-align: center; padding: 80px 20px;
      display: flex; flex-direction: column; align-items: center; gap: 16px;
    }
    .empty-state span { font-size: 4rem; }
    .empty-state h3 { margin: 0; }
    .empty-state p { color: var(--text-secondary); max-width: 400px; line-height: 1.6; }
  `]
})
export class ChatComponent implements OnInit {
  rooms: ChatRoom[] = [];
  loading = true;
  currentUserId: number;

  constructor(private api: ApiService, private auth: AuthService) {
    this.currentUserId = this.auth.currentUser!.id;
  }

  ngOnInit(): void {
    this.api.getChatRooms().subscribe({
      next: (rooms) => { this.rooms = rooms; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  getPartnerName(room: ChatRoom): string {
    return room.owner.id === this.currentUserId ? room.renter.name : room.owner.name;
  }
}
