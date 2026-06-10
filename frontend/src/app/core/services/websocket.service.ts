import { Injectable, OnDestroy } from '@angular/core';
import { Observable, Subject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Message } from '../models/models';

// NOTE: Install: npm install @stomp/rx-stomp sockjs-client
declare const SockJS: any;
declare const Stomp: any;

@Injectable({ providedIn: 'root' })
export class WebSocketService implements OnDestroy {
  private stompClient: any = null;
  private messageSubjects = new Map<string, Subject<any>>();
  private connected = false;

  connect(token: string): void {
    const socket = new SockJS(environment.wsUrl);
    this.stompClient = Stomp.over(socket);
    this.stompClient.debug = null; // silence logs

    this.stompClient.connect(
      { Authorization: `Bearer ${token}` },
      () => {
        this.connected = true;
        console.log('[WebSocket] Connected');
        // Re-subscribe any pending subscriptions
        this.messageSubjects.forEach((_, topic) => this.subscribe(topic));
      },
      (error: any) => {
        this.connected = false;
        console.error('[WebSocket] Error:', error);
        // Reconnect after 3s
        setTimeout(() => this.connect(token), 3000);
      }
    );
  }

  subscribe<T>(topic: string): Observable<T> {
    if (!this.messageSubjects.has(topic)) {
      const subject = new Subject<T>();
      this.messageSubjects.set(topic, subject);

      if (this.connected && this.stompClient) {
        this.stompClient.subscribe(topic, (frame: any) => {
          subject.next(JSON.parse(frame.body));
        });
      }
    }
    return this.messageSubjects.get(topic)!.asObservable();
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

  // Tracking convenience
  subscribeToTracking(bookingId: number): Observable<any> {
    return this.subscribe<any>(`/topic/tracking/${bookingId}`);
  }

  subscribeToSos(bookingId: number): Observable<any> {
    return this.subscribe<any>(`/topic/sos/${bookingId}`);
  }

  sendGpsPing(bookingId: number, lat: number, lng: number): void {
    this.send('/tracking.ping', { bookingId, lat, lng });
  }

  disconnect(): void {
    if (this.stompClient && this.connected) {
      this.stompClient.disconnect();
      this.connected = false;
    }
  }

  ngOnDestroy(): void {
    this.disconnect();
  }
}
