import { Component, OnInit, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { GoogleMap, MapMarker } from '@angular/google-maps';
import { Subscription, interval, timer, map, takeWhile } from 'rxjs';
import { ApiService } from '../../../core/services/api.service';
import { WebSocketService } from '../../../core/services/websocket.service';
import { AuthService } from '../../../core/services/auth.service';
import { Booking } from '../../../core/models/models';

@Component({
  selector: 'app-active-ride',
  standalone: true,
  imports: [CommonModule, RouterLink, GoogleMap, MapMarker],
  template: `
    <div class="ride-page">
      <!-- Header -->
      <div class="ride-header">
        <div class="container flex-between">
          <div>
            <h2>🟢 Active Ride</h2>
            <span *ngIf="booking" class="booking-code">{{ booking.bookingCode }}</span>
          </div>
          <div class="ride-timer">
            <span class="timer-label">Time Left</span>
            <span class="timer-value">{{ timeLeft }}</span>
          </div>
        </div>
      </div>

      <div class="container ride-content">
        <!-- Map Placeholder -->
        <div class="map-container card" *ngIf="mapOptions">
          <google-map
            height="350px"
            width="100%"
            [options]="mapOptions"
            [center]="mapCenter"
          >
            <map-marker
              [position]="markerPosition"
              [options]="markerOptions"
            ></map-marker>
          </google-map>
          <div class="map-overlay" *ngIf="speed > 0">{{ speed }} km/h</div>
        </div>

        <!-- Ride Info Card -->
        <div class="ride-info card" *ngIf="booking">
          <div class="vehicle-preview">
            <img [src]="booking.vehicle.primaryImageUrl || 'assets/default-vehicle.png'"
                 [alt]="booking.vehicle.brand" class="vehicle-thumb" />
            <div>
              <h3>{{ booking.vehicle.brand }} {{ booking.vehicle.model }}</h3>
              <span class="badge badge-active">{{ booking.status }}</span>
            </div>
          </div>
          <div class="trip-details">
            <div class="detail-row">
              <span>📍 Pickup</span>
              <span>{{ booking.pickupLocation || 'As agreed' }}</span>
            </div>
            <div class="detail-row">
              <span>📅 Return by</span>
              <span>{{ booking.endTime | date: 'MMM d, h:mm a' }}</span>
            </div>
          </div>
        </div>

        <!-- Action Buttons -->
        <div class="ride-actions">
          <a [routerLink]="['/chat']" class="btn btn-ghost">
            💬 Message Owner
          </a>
          <a [routerLink]="['/bookings', bookingId, 'inspect', 'POST']" class="btn btn-primary">
            📸 End Ride & Inspect
          </a>
        </div>
      </div>

      <!-- SOS Button -->
      <button class="sos-btn" (click)="triggerSos()" *ngIf="!sosTriggered" title="Emergency SOS">
        <span>🆘</span>
        <span>SOS</span>
      </button>

      <div class="sos-active" *ngIf="sosTriggered">
        <div class="sos-pulse">🆘 SOS ACTIVE — Help is on the way!</div>
      </div>
    </div>
  `,
  styles: [`
    .ride-page { min-height: 100vh; background: var(--bg-base); }

    .ride-header {
      background: var(--bg-surface);
      border-bottom: 1px solid var(--glass-border);
      padding: 20px 0;
      margin-bottom: 24px;
    }
    .booking-code { color: var(--primary-light); font-size: 0.875rem; }

    .ride-timer { text-align: right; }
    .timer-label { display: block; font-size: 0.75rem; color: var(--text-secondary); }
    .timer-value { font-size: 1.5rem; font-weight: 700; color: var(--success); font-variant-numeric: tabular-nums; }

    .ride-content { display: flex; flex-direction: column; gap: 20px; max-width: 640px; margin: 0 auto 120px; }

    .map-container { padding: 0; overflow: hidden; }
    .map-placeholder {
      height: 300px; display: flex; flex-direction: column;
      align-items: center; justify-content: center; gap: 12px;
      background: linear-gradient(135deg, var(--bg-elevated), var(--bg-card));
      color: var(--text-secondary);
    }
    .map-pin-pulse { font-size: 3rem; animation: pulse-glow 2s infinite; }
    .coordinates {
      display: flex; gap: 12px; align-items: center;
      background: var(--glass); padding: 6px 14px; border-radius: var(--radius-full);
      font-size: 0.8rem;
    }
    .speed-badge {
      background: var(--success); color: #000; padding: 2px 8px;
      border-radius: var(--radius-full); font-weight: 600; font-size: 0.75rem;
    }

    .vehicle-preview { display: flex; align-items: center; gap: 16px; margin-bottom: 20px; }
    .vehicle-thumb { width: 80px; height: 60px; object-fit: cover; border-radius: var(--radius-md); }

    .trip-details { display: flex; flex-direction: column; gap: 12px; }
    .detail-row {
      display: flex; justify-content: space-between;
      padding: 10px 0; border-bottom: 1px solid var(--glass-border);
      font-size: 0.9rem;
    }
    .detail-row span:first-child { color: var(--text-secondary); }

    .ride-actions { display: flex; gap: 12px; }
    .ride-actions .btn { flex: 1; justify-content: center; }

    .sos-active {
      position: fixed; bottom: 0; left: 0; right: 0;
      background: linear-gradient(135deg, var(--danger), #FF1744);
      padding: 20px; text-align: center; z-index: 999;
    }
    .sos-pulse { font-weight: 700; font-size: 1.1rem; color: #fff; animation: pulse-glow 1s infinite; }
  `]
})
export class ActiveRideComponent implements OnInit, OnDestroy {
  bookingId!: number;
  booking: Booking | null = null;
  speed = 0;
  timeLeft = '--:--';
  sosTriggered = false;

  private subs: Subscription[] = [];
  private gpsInterval: any;
  private timerSub: Subscription | null = null;

  // Map properties
  mapOptions: google.maps.MapOptions | null = null;
  mapCenter: google.maps.LatLngLiteral = { lat: 20.5937, lng: 78.9629 }; // Default to India
  markerPosition: google.maps.LatLngLiteral = this.mapCenter;
  markerOptions: google.maps.MarkerOptions = { icon: 'assets/marker-bike.svg' };

  constructor(
    private route: ActivatedRoute,
    private api: ApiService,
    private ws: WebSocketService,
    private auth: AuthService
  ) {}

  ngOnInit(): void {
    this.bookingId = Number(this.route.snapshot.params['id']);

    // Fetch the specific booking directly
    this.api.getBookingById(this.bookingId).subscribe(booking => {
      this.booking = booking;
      this.startTimer();
      this.initializeMap();
    });

    // Start GPS ping every 10 seconds
    this.startGpsTracking();

    // Subscribe to SOS updates via WebSocket
    const sosSub = this.ws.subscribeToSos(this.bookingId).subscribe(event => {
      if (event.status === 'RESOLVED') this.sosTriggered = false;
    });
    this.subs.push(sosSub);
  }

  initializeMap(): void {
    this.mapOptions = {
      center: this.mapCenter,
      zoom: 15,
      disableDefaultUI: true,
      mapTypeId: 'roadmap',
      // Basic map styling
      styles: [
        { elementType: 'geometry', stylers: [{ color: '#242f3e' }] },
        { elementType: 'labels.text.stroke', stylers: [{ color: '#242f3e' }] },
        { elementType: 'labels.text.fill', stylers: [{ color: '#746855' }] },
      ]
    };
  }

  startGpsTracking(): void {
    if ('geolocation' in navigator) {
      this.gpsInterval = setInterval(() => {
        navigator.geolocation.getCurrentPosition(pos => {
          const newPos = { lat: pos.coords.latitude, lng: pos.coords.longitude };
          this.mapCenter = newPos;
          this.markerPosition = newPos;
          this.speed = Math.round((pos.coords.speed || 0) * 3.6); // m/s to km/h

          // Send via WebSocket
          this.ws.sendGpsPing(this.bookingId, newPos.lat, newPos.lng);
        });
      }, 10000);
    }
  }

  startTimer(): void {
    if (this.timerSub) this.timerSub.unsubscribe();

    const endTime = new Date(this.booking!.endTime).getTime();

    this.timerSub = timer(0, 1000).pipe(
      map(() => endTime - Date.now()),
      takeWhile(diff => diff >= 0, true) // `true` includes the last value (0 or negative)
    ).subscribe(diff => {
      if (diff <= 0) {
        this.timeLeft = '00:00';
      } else {
        const h = Math.floor(diff / 3600000);
        const m = Math.floor((diff % 3600000) / 60000);
        this.timeLeft = `${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}`;
      }
    });
    this.subs.push(this.timerSub);
  }

  triggerSos(): void {
    if (!confirm('🆘 Are you sure you want to trigger SOS? This will alert the vehicle owner and your emergency contact.')) return;

    navigator.geolocation.getCurrentPosition(pos => {
      this.api.triggerSos({
        bookingId: this.bookingId,
        lat: pos.coords.latitude,
        lng: pos.coords.longitude,
        description: 'SOS triggered from Rently app'
      }).subscribe(() => {
        this.sosTriggered = true;
      });
    });
  }

  ngOnDestroy(): void {
    this.subs.forEach(s => s.unsubscribe());
    if (this.gpsInterval) clearInterval(this.gpsInterval);
  }
}
