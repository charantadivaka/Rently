import { Injectable, OnDestroy } from '@angular/core';
import { BehaviorSubject, Observable, Subject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Message } from '../models/models';

import SockJS from 'sockjs-client';
import { Stomp } from '@stomp/stompjs';

@Injectable({ providedIn: 'root' })
export class WebSocketService implements OnDestroy {
  private stompClient: any = null;
  private messageSubjects = new Map<string, Subject<any>>();
  private stompSubscriptions = new Map<string, any>();
  private subscriberCounts = new Map<string, number>();
  private connected = false;
  private connecting = false;
  private shouldReconnect = false;
  private currentToken: string | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;

  private connectionStatusSubject = new BehaviorSubject<boolean>(false);
  connected$ = this.connectionStatusSubject.asObservable();

  connect(token: string): void {
    if (!token) {
      return;
    }
    if ((this.connected || this.connecting) && this.currentToken === token) {
      return;
    }

    this.clearReconnectTimer();
    this.teardownClient();

    this.currentToken = token;
    this.shouldReconnect = true;
    this.connecting = true;

    const socket = new SockJS(environment.wsUrl);
    const client = Stomp.over(socket);
    client.debug = () => {}; // silence logs
    this.stompClient = client;

    client.connect(
      { Authorization: `Bearer ${token}` },
      () => {
        if (this.stompClient !== client) {
          return;
        }
        this.connected = true;
        this.connecting = false;
        this.connectionStatusSubject.next(true);
        this.stompSubscriptions.clear();
        // Bind STOMP subscriptions for all registered topic subjects
        this.messageSubjects.forEach((subject, topic) => {
          this.bindStompSubscription(topic, subject);
        });
      },
      (error: any) => {
        if (this.stompClient !== client) {
          return;
        }
        this.connected = false;
        this.connecting = false;
        this.connectionStatusSubject.next(false);
        this.stompSubscriptions.clear();
        console.error('[WebSocket] Error:', error);

        if (this.shouldReconnect && this.currentToken) {
          const reconnectToken = this.currentToken;
          this.reconnectTimer = setTimeout(() => {
            if (this.shouldReconnect && this.currentToken === reconnectToken) {
              this.connect(reconnectToken);
            }
          }, 3000);
        }
      }
    );
  }

  subscribe<T>(topic: string): Observable<T> {
    return new Observable<T>(observer => {
      let subject = this.messageSubjects.get(topic);
      if (!subject) {
        subject = new Subject<T>();
        this.messageSubjects.set(topic, subject);
      }
      const nextCount = (this.subscriberCounts.get(topic) ?? 0) + 1;
      this.subscriberCounts.set(topic, nextCount);

      const innerSub = subject.subscribe(observer);
      this.bindStompSubscription(topic, subject);

      return () => {
        innerSub.unsubscribe();
        const remaining = (this.subscriberCounts.get(topic) ?? 1) - 1;
        if (remaining <= 0) {
          this.subscriberCounts.delete(topic);
          const stompSub = this.stompSubscriptions.get(topic);
          if (stompSub) {
            try { stompSub.unsubscribe(); } catch {}
            this.stompSubscriptions.delete(topic);
          }
          this.messageSubjects.delete(topic);
        } else {
          this.subscriberCounts.set(topic, remaining);
        }
      };
    });
  }

  private bindStompSubscription(topic: string, subject: Subject<any>): void {
    if (!this.connected || !this.stompClient || this.stompSubscriptions.has(topic)) {
      return;
    }

    const stompSub = this.stompClient.subscribe(topic, (frame: any) => {
      try {
        subject.next(JSON.parse(frame.body));
      } catch (e) {
        console.error(`[WebSocket] Failed to parse frame on ${topic}:`, e);
      }
    });
    this.stompSubscriptions.set(topic, stompSub);
  }

  send(destination: string, body: any): void {
    if (this.connected && this.stompClient) {
      this.stompClient.send(`/app${destination}`, {}, JSON.stringify(body));
    }
  }

  // Chat convenience
  subscribeToRoom(roomId: number): Observable<Message> {
    return this.subscribe<Message>(`/topic/chat/${roomId}`);
  }

  sendChatMessage(roomId: number, content: string): void {
    this.send('/chat.send', { roomId, content });
  }

  sendPresence(roomId: number): void {
    this.send('/chat.presence', roomId);
  }

  // Tracking convenience
  subscribeToTracking(bookingId: number): Observable<any> {
    return this.subscribe<any>(`/topic/tracking/${bookingId}`);
  }

  subscribeToSos(bookingId: number): Observable<any> {
    return this.subscribe<any>(`/topic/sos/${bookingId}`);
  }

  sendGpsPing(bookingId: number, lat: number, lng: number, speedKmph?: number): void {
    const payload: Record<string, unknown> = { bookingId, lat, lng };
    if (speedKmph !== undefined && speedKmph !== null && !Number.isNaN(speedKmph)) {
      payload['speedKmph'] = speedKmph;
    }
    this.send('/tracking.ping', payload);
  }

  disconnect(): void {
    this.shouldReconnect = false;
    this.connecting = false;
    this.currentToken = null;
    this.clearReconnectTimer();
    this.teardownClient();
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer !== null) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }

  private teardownClient(): void {
    this.stompSubscriptions.forEach(sub => {
      try { sub?.unsubscribe(); } catch {}
    });
    this.stompSubscriptions.clear();

    if (this.stompClient) {
      const client = this.stompClient;
      this.stompClient = null;
      if (this.connected) {
        try { client.disconnect(() => {}); } catch {}
      }
    }
    this.connected = false;
    this.connectionStatusSubject.next(false);
  }

  ngOnDestroy(): void {
    this.disconnect();
  }
}
