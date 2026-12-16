import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { WebSocketService } from './websocket.service';
import { environment as prodEnv } from '../../../environments/environment.prod';

describe('WebSocketService', () => {
  let ws: WebSocketService;

  beforeEach(() => {
    ws = new WebSocketService();
  });

  it('binds pre-connect subscriptions once STOMP client becomes connected', () => {
    const received: any[] = [];
    ws.subscribeToRoom(42).subscribe(msg => received.push(msg));

    const boundHandlers = new Map<string, (frame: { body: string }) => void>();
    let unsubscribeCount = 0;

    (ws as any).stompClient = {
      subscribe: (topic: string, handler: (frame: { body: string }) => void) => {
        boundHandlers.set(topic, handler);
        return { unsubscribe: () => { unsubscribeCount++; } };
      },
      send: () => {},
      disconnect: (cb?: () => void) => cb?.()
    };
    (ws as any).connected = true;

    // Simulate connect callback binding existing messageSubjects
    (ws as any).messageSubjects.forEach((subject: any, topic: string) => {
      (ws as any).bindStompSubscription(topic, subject);
    });

    // Calling subscribe again for same topic must not double-bind on STOMP
    ws.subscribeToRoom(42).subscribe();

    assert.equal(boundHandlers.size, 1);
    boundHandlers.get('/topic/chat/42')!({ body: JSON.stringify({ id: 7, content: 'Hello!' }) });
    assert.deepEqual(received, [{ id: 7, content: 'Hello!' }]);

    ws.disconnect();
    assert.equal(unsubscribeCount, 1);
  });

  it('sends /app messages only when connected and skips when disconnected', () => {
    const sent: Array<{ dest: string; body: string }> = [];
    ws.sendChatMessage(10, 'ignored while offline');
    assert.equal(sent.length, 0);

    (ws as any).stompClient = {
      send: (dest: string, _headers: Record<string, string>, body: string) => {
        sent.push({ dest, body });
      },
      disconnect: (cb?: () => void) => cb?.()
    };
    (ws as any).connected = true;

    ws.sendPresence(10);
    ws.sendGpsPing(5, 12.97, 77.59);

    assert.deepEqual(sent, [
      { dest: '/app/chat.presence', body: '10' },
      { dest: '/app/tracking.ping', body: JSON.stringify({ bookingId: 5, lat: 12.97, lng: 77.59 }) }
    ]);
  });

  it('uses an http(s) scheme for production SockJS wsUrl', () => {
    assert.match(prodEnv.wsUrl, /^https?:\/\//);
  });
});
