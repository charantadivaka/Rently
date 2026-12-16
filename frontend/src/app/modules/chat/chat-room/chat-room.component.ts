import { Component, OnInit, OnDestroy, ViewChild, ElementRef, AfterViewChecked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { interval, Subscription } from 'rxjs';
import { ApiService } from '../../../core/services/api.service';
import { WebSocketService } from '../../../core/services/websocket.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../core/services/toast.service';
import { Message } from '../../../core/models/models';

@Component({
  selector: 'app-chat-room',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="chat-page">
      <div class="chat-header">
        <div class="container flex-between">
          <div class="chat-partner">
            <div class="partner-avatar">{{ partnerInitial }}</div>
            <div>
              <h3>{{ partnerName }}</h3>
              <span class="online-status" [class.online]="isOnline">
                {{ isOnline ? '● Online' : '○ Offline' }}
              </span>
            </div>
          </div>
          <div class="privacy-badge">🔒 End-to-end masked</div>
        </div>
      </div>

      <!-- Messages -->
      <div class="messages-area" #scrollArea>
        <div class="container">
          <div *ngIf="hasMoreHistory" class="load-more-wrap">
            <button class="btn btn-ghost btn-sm" (click)="loadOlderMessages()" [disabled]="loadingMore">
              {{ loadingMore ? 'Loading...' : '↑ Load older messages' }}
            </button>
          </div>

          <div *ngIf="loadError" class="chat-error-banner">{{ loadError }}</div>

          <div *ngFor="let msg of messages"
               class="message-bubble"
               [class.own]="msg.senderId === currentUserId">
            <div class="bubble">
              <p>{{ msg.content }}</p>
              <span class="bubble-time">{{ msg.sentAt | date:'shortTime' }}</span>
              <span *ngIf="msg.senderId === currentUserId" class="read-tick">
                {{ msg.read ? '✓✓' : '✓' }}
              </span>
            </div>
          </div>

          <div *ngIf="messages.length === 0" class="empty-chat">
            <span>💬</span>
            <p>No messages yet. Say hello!</p>
            <small>Your phone number is never shared. All messages are private to this booking.</small>
          </div>
        </div>
      </div>

      <!-- Input -->
      <div class="chat-input-area">
        <div class="container">
          <div class="input-row">
            <input
              #msgInput
              type="text" class="form-input"
              placeholder="Type a message..."
              [(ngModel)]="newMessage"
              (keyup.enter)="sendMessage()"
              id="chat-message-input" />
              <button class="btn btn-primary" (click)="sendMessage()" [disabled]="sending || !newMessage.trim()">
              {{ sending ? 'Sending...' : 'Send ➤' }}
            </button>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .chat-page { display: flex; flex-direction: column; height: calc(100vh - 65px); }

    .chat-header {
      background: var(--bg-surface);
      border-bottom: 1px solid var(--glass-border);
      padding: 16px 0;
    }

    .chat-partner { display: flex; align-items: center; gap: 14px; }
    .partner-avatar {
      width: 44px; height: 44px; border-radius: 50%;
      background: linear-gradient(135deg, var(--primary), var(--accent));
      display: flex; align-items: center; justify-content: center;
      font-weight: 700; font-size: 1.1rem; color: #fff;
    }
    .chat-partner h3 { font-size: 1rem; margin-bottom: 2px; }
    .online-status { font-size: 0.75rem; color: var(--text-muted); }
    .online-status.online { color: var(--success); }

    .privacy-badge {
      font-size: 0.75rem; color: var(--text-muted);
      background: var(--glass); padding: 4px 10px; border-radius: var(--radius-full);
    }

    .messages-area {
      flex: 1; overflow-y: auto; padding: 24px 0;
    }
    .load-more-wrap {
      display: flex; justify-content: center; margin-bottom: 16px;
    }
    .chat-error-banner {
      background: rgba(231, 76, 60, 0.12);
      border: 1px solid rgba(231, 76, 60, 0.35);
      color: var(--danger); padding: 10px 14px; border-radius: var(--radius-sm);
      margin-bottom: 14px; text-align: center; font-size: 0.85rem;
    }

    .message-bubble {
      display: flex; margin-bottom: 16px;
    }
    .message-bubble.own { justify-content: flex-end; }

    .bubble {
      max-width: 70%; padding: 12px 16px;
      background: var(--bg-card);
      border: 1px solid var(--glass-border);
      border-radius: var(--radius-md);
      position: relative;
    }
    .message-bubble.own .bubble {
      background: linear-gradient(135deg, var(--primary-dark), var(--primary));
      border-color: transparent;
    }

    .bubble p { margin: 0 0 4px; font-size: 0.95rem; line-height: 1.4; }
    .bubble-time {
      font-size: 0.7rem; color: rgba(255,255,255,0.5);
      display: inline-block;
    }
    .read-tick { font-size: 0.7rem; color: rgba(255,255,255,0.7); margin-left: 6px; }

    .empty-chat {
      text-align: center; padding: 60px 20px;
      display: flex; flex-direction: column; align-items: center; gap: 12px;
      color: var(--text-secondary);
    }
    .empty-chat span { font-size: 3rem; }
    .empty-chat small { font-size: 0.8rem; max-width: 300px; }

    .chat-input-area {
      background: var(--bg-surface);
      border-top: 1px solid var(--glass-border);
      padding: 16px 0;
    }
    .input-row { display: flex; gap: 12px; }
    .input-row .form-input { flex: 1; }
  `]
})
export class ChatRoomComponent implements OnInit, OnDestroy, AfterViewChecked {
  @ViewChild('scrollArea') scrollArea!: ElementRef;

  roomId!: number;
  messages: Message[] = [];
  newMessage = '';
  currentUserId!: number;
  partnerName = 'Chat Partner';
  partnerInitial = '?';
  isOnline = false;
  currentPage = 0;
  hasMoreHistory = false;
  loadingMore = false;
  sending = false;
  loadError = '';

  private subs = new Subscription();
  private shouldScrollToBottom = false;

  constructor(
    private route: ActivatedRoute,
    private api: ApiService,
    private ws: WebSocketService,
    private auth: AuthService,
    private toast: ToastService
  ) {}

  ngOnInit(): void {
    this.roomId = Number(this.route.snapshot.params['roomId']);
    this.currentUserId = this.auth.currentUser?.id ?? 0;

    if (this.auth.token) {
      this.ws.connect(this.auth.token);
    }

    // Load room metadata to display chat partner name
    this.subs.add(
      this.api.getChatRooms().subscribe({
        next: rooms => {
          const room = rooms.find(r => r.id === this.roomId);
          if (room) {
            const partner = room.owner.id === this.currentUserId ? room.renter : room.owner;
            this.partnerName = partner?.name || 'Chat Partner';
            this.partnerInitial = this.partnerName.charAt(0).toUpperCase() || '?';
          }
        },
        error: () => {}
      })
    );

    // Load latest history page (backend returns newest first) and reverse chronologically
    this.subs.add(
      this.api.getMessages(this.roomId, 0).subscribe({
        next: page => {
          this.messages = [...page.content].reverse();
          this.currentPage = page.number ?? 0;
          this.hasMoreHistory = (page.number + 1) < page.totalPages;
          this.loadError = '';
          this.shouldScrollToBottom = true;
        },
        error: () => {
          this.loadError = 'Unable to load chat history.';
        }
      })
    );

    // Subscribe to real-time messages
    this.subs.add(
      this.ws.subscribeToRoom(this.roomId).subscribe(msg => {
        if (!this.messages.some(m => m.id === msg.id)) {
          this.messages.push(msg);
          this.shouldScrollToBottom = true;
        }
      })
    );

    // Track connection state & emit initial presence
    this.subs.add(
      this.ws.connected$.subscribe(connected => {
        this.isOnline = connected;
        if (connected) {
          this.ws.sendPresence(this.roomId);
        }
      })
    );

    // Periodic presence heartbeat while in chat room
    this.subs.add(
      interval(20000).subscribe(() => {
        if (this.isOnline) {
          this.ws.sendPresence(this.roomId);
        }
      })
    );
  }

  loadOlderMessages(): void {
    if (this.loadingMore || !this.hasMoreHistory) return;
    this.loadingMore = true;
    const nextPage = this.currentPage + 1;
    this.subs.add(
      this.api.getMessages(this.roomId, nextPage).subscribe({
        next: page => {
          const existingIds = new Set(this.messages.map(m => m.id));
          const olderChronological = [...page.content].reverse().filter(m => !existingIds.has(m.id));
          this.messages = [...olderChronological, ...this.messages];
          this.currentPage = page.number ?? nextPage;
          this.hasMoreHistory = (page.number + 1) < page.totalPages;
          this.loadingMore = false;
        },
        error: () => {
          this.loadingMore = false;
          this.toast.show('Could not load older messages.', 'error');
        }
      })
    );
  }

  sendMessage(): void {
    const content = this.newMessage.trim();
    if (!content || this.sending) return;

    this.sending = true;
    this.newMessage = '';

    // Send via REST — the backend broadcasts to WebSocket subscribers
    this.api.sendMessage(this.roomId, content).subscribe({
      next: msg => {
        this.sending = false;
        if (!this.messages.some(m => m.id === msg.id)) {
          this.messages.push(msg);
          this.shouldScrollToBottom = true;
        }
      },
      error: err => {
        this.sending = false;
        if (!this.newMessage.trim()) {
          this.newMessage = content;
        }
        this.toast.show(err?.error?.message || 'Failed to send message.', 'error');
      }
    });
  }

  ngAfterViewChecked(): void {
    if (this.shouldScrollToBottom) {
      this.scrollToBottom();
      this.shouldScrollToBottom = false;
    }
  }

  private scrollToBottom(): void {
    try {
      const el = this.scrollArea.nativeElement;
      el.scrollTop = el.scrollHeight;
    } catch {}
  }

  ngOnDestroy(): void {
    this.subs.unsubscribe();
  }
}
