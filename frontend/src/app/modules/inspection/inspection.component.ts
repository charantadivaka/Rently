import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService } from '../../core/services/api.service';
import { ToastService } from '../../core/services/toast.service';

@Component({
  selector: 'app-inspection',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="inspection-page">
      <div class="container">

        <div class="page-header animate-fade-up">
          <div>
            <h1>{{ isPre ? '🔍 Pre-Ride Inspection' : '📸 Post-Ride Inspection' }}</h1>
            <p class="subtitle">
              {{ isPre
                ? 'Document the vehicle condition before your ride starts.'
                : 'Document the vehicle condition after returning it.' }}
            </p>
          </div>
          <div class="inspection-type-badge" [class.pre]="isPre" [class.post]="!isPre">
            {{ isPre ? 'PRE-INSPECTION' : 'POST-INSPECTION' }}
          </div>
        </div>

        <div class="inspection-layout" *ngIf="!submitted">

          <!-- Photo Upload Section -->
          <div class="photos-section card animate-fade-up">
            <h3>📷 Vehicle Photos</h3>
            <p class="section-desc">
              Upload clear photos from all angles: front, rear, left, right sides, and odometer.
            </p>

            <div class="photo-grid">
              <label *ngFor="let slot of photoSlots; let i = index"
                     class="photo-slot"
                     [class.has-photo]="uploadedPhotos[i]"
                     [for]="'photo-' + i">
                <input [id]="'photo-' + i" type="file"
                       accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp"
                       style="display:none"
                       (change)="onPhotoSelected($event, i)" />
                <div class="slot-content" *ngIf="!uploadedPhotos[i]">
                  <span class="slot-icon">📸</span>
                  <span class="slot-label">{{ slot }}</span>
                </div>
                <img *ngIf="uploadedPhotos[i]" [src]="uploadedPhotos[i]"
                     class="slot-preview" [alt]="slot" />
                <div class="slot-overlay" *ngIf="uploadedPhotos[i]">
                  <span>{{ slot }}</span>
                  <button class="remove-btn" (click)="removePhoto(i, $event)">✕</button>
                </div>
              </label>
            </div>
          </div>

          <!-- Checklist -->
          <div class="checklist-section card animate-fade-up">
            <h3>✅ Condition Checklist</h3>
            <p class="section-desc">Mark any damages or issues observed.</p>

            <div class="checklist">
              <label *ngFor="let item of checklist" class="check-item">
                <input type="checkbox" [(ngModel)]="item.checked"
                       [name]="'check-' + item.label" />
                <div class="check-content">
                  <span class="check-icon">{{ item.icon }}</span>
                  <div>
                    <strong>{{ item.label }}</strong>
                    <small>{{ item.desc }}</small>
                  </div>
                </div>
              </label>
            </div>

            <!-- Notes -->
            <div class="form-group" style="margin-top: 24px;">
              <label class="form-label">📝 Additional Notes</label>
              <textarea class="form-input" rows="4"
                        placeholder="Describe any damages, issues, or special conditions..."
                        [(ngModel)]="notes" name="notes"></textarea>
            </div>

            <!-- Fuel Level -->
            <div class="form-group">
              <label class="form-label">⛽ Fuel Level</label>
              <div class="fuel-selector">
                <button *ngFor="let f of fuelLevels"
                        class="fuel-btn"
                        [class.active]="fuelLevel === f.value"
                        (click)="fuelLevel = f.value">
                  {{ f.icon }} {{ f.label }}
                </button>
              </div>
            </div>

            <!-- Submit -->
            <div class="submit-section">
              <div class="submit-info">
                <p>
                  <strong>{{ uploadedPhotoCount }}</strong> of {{ photoSlots.length }} photos uploaded
                </p>
                <p *ngIf="uploadedPhotoCount < 2" class="warning-text">
                  ⚠️ Please upload at least 2 photos
                </p>
              </div>
              <button class="btn btn-primary"
                      (click)="submit()"
                      [disabled]="submitting || uploadedPhotoCount < 2">
                <span *ngIf="submitting" class="spinner-sm"></span>
                {{ submitting ? 'Submitting...' : (isPre ? 'Start Ride 🚀' : 'Complete Return 🏁') }}
              </button>
            </div>
          </div>
        </div>

        <!-- Success State -->
        <div class="success-card card animate-fade-up" *ngIf="submitted">
          <span class="success-icon">{{ isPre ? '✅' : '🏁' }}</span>
          <h3>{{ isPre ? 'Inspection Submitted!' : 'Return Complete!' }}</h3>
          <p>{{ isPre
            ? 'Your pre-ride inspection has been saved. Click Start Ride to activate your trip.'
            : 'Post-ride inspection complete. The security deposit will be processed within 48 hours.' }}
          </p>
          <p *ngIf="startError" class="warning-text">{{ startError }}</p>
          <div style="display:flex; gap:12px; flex-wrap:wrap; justify-content:center;">
            <button class="btn btn-primary" (click)="navigate()" [disabled]="startingRide">
              {{ startingRide ? 'Starting Ride...' : (isPre ? 'Start Ride →' : 'View My Rentals →') }}
            </button>
            <a *ngIf="isPre" routerLink="/bookings" class="btn btn-ghost">Back to My Rentals</a>
          </div>
        </div>

      </div>
    </div>
  `,
  styles: [`
    .inspection-page { padding: 40px 0 80px; min-height: 100vh; }

    .page-header {
      display: flex; justify-content: space-between; align-items: flex-start;
      margin-bottom: 36px; gap: 20px; flex-wrap: wrap;
    }
    .page-header h1 { font-size: clamp(1.4rem, 3vw, 2rem); margin-bottom: 6px; }
    .subtitle { color: var(--text-secondary); max-width: 480px; }

    .inspection-type-badge {
      padding: 8px 20px; border-radius: var(--radius-full);
      font-size: 0.8rem; font-weight: 700; letter-spacing: 0.05em;
    }
    .inspection-type-badge.pre { background: rgba(52,152,219,0.15); color: var(--info); }
    .inspection-type-badge.post { background: rgba(108,99,255,0.15); color: var(--primary-light); }

    .inspection-layout {
      display: grid; grid-template-columns: 1fr 400px;
      gap: 28px; align-items: start;
    }
    @media (max-width: 900px) { .inspection-layout { grid-template-columns: 1fr; } }

    /* Photo Grid */
    .photos-section h3, .checklist-section h3 { font-size: 1rem; margin-bottom: 8px; }
    .section-desc { font-size: 0.85rem; color: var(--text-secondary); margin-bottom: 20px; }

    .photo-grid {
      display: grid; grid-template-columns: repeat(auto-fill, minmax(130px, 1fr));
      gap: 12px;
    }
    .photo-slot {
      aspect-ratio: 4/3; border-radius: var(--radius-md);
      border: 2px dashed var(--glass-border);
      background: var(--bg-elevated);
      cursor: pointer; overflow: hidden; position: relative;
      transition: all var(--transition); display: flex; align-items: center; justify-content: center;
    }
    .photo-slot:hover { border-color: var(--primary); background: rgba(108,99,255,0.05); }
    .photo-slot.has-photo { border-style: solid; border-color: var(--primary); }

    .slot-content { display: flex; flex-direction: column; align-items: center; gap: 6px; padding: 12px; }
    .slot-icon { font-size: 1.8rem; }
    .slot-label { font-size: 0.7rem; color: var(--text-secondary); text-align: center; }

    .slot-preview { width: 100%; height: 100%; object-fit: cover; }
    .slot-overlay {
      position: absolute; bottom: 0; left: 0; right: 0;
      background: rgba(0,0,0,0.7); padding: 6px 8px;
      display: flex; justify-content: space-between; align-items: center;
    }
    .slot-overlay span { font-size: 0.65rem; color: rgba(255,255,255,0.8); }
    .remove-btn {
      background: none; border: none; color: var(--danger);
      cursor: pointer; font-size: 0.8rem; padding: 0;
    }

    /* Checklist */
    .checklist { display: flex; flex-direction: column; gap: 12px; }
    .check-item {
      display: flex; align-items: center; gap: 14px;
      padding: 14px; border-radius: var(--radius-md);
      background: var(--bg-elevated); cursor: pointer;
      transition: all var(--transition);
    }
    .check-item:hover { background: var(--bg-card); }
    .check-item input[type=checkbox] { width: 18px; height: 18px; accent-color: var(--primary); flex-shrink: 0; }
    .check-content { display: flex; gap: 12px; align-items: center; }
    .check-icon { font-size: 1.4rem; }
    .check-content strong { display: block; font-size: 0.875rem; }
    .check-content small { font-size: 0.75rem; color: var(--text-secondary); }

    /* Fuel selector */
    .fuel-selector { display: flex; gap: 8px; flex-wrap: wrap; }
    .fuel-btn {
      padding: 8px 14px; border-radius: var(--radius-full); cursor: pointer;
      background: var(--bg-elevated); border: 1px solid var(--glass-border);
      color: var(--text-secondary); font-size: 0.85rem; transition: all var(--transition);
    }
    .fuel-btn.active { background: var(--primary); border-color: var(--primary); color: #fff; }

    /* Submit */
    .submit-section { display: flex; align-items: center; justify-content: space-between; margin-top: 24px; flex-wrap: wrap; gap: 16px; }
    .submit-info p { font-size: 0.875rem; color: var(--text-secondary); }
    .warning-text { color: var(--warning) !important; }

    /* Success */
    .success-card {
      text-align: center; padding: 60px;
      display: flex; flex-direction: column; align-items: center; gap: 16px;
      margin-top: 28px;
    }
    .success-icon { font-size: 4rem; }
    .success-card h3 { font-size: 1.5rem; }
    .success-card p { color: var(--text-secondary); max-width: 480px; }

    .spinner-sm {
      width: 16px; height: 16px; border: 2px solid rgba(255,255,255,0.3);
      border-top-color: #fff; border-radius: 50%;
      animation: spin 0.8s linear infinite; display: inline-block;
    }
  `]
})
export class InspectionComponent implements OnInit {
  bookingId!: number;
  type: 'PRE' | 'POST' = 'PRE';
  get isPre(): boolean { return this.type === 'PRE'; }

  uploadedPhotos: (string | null)[] = [];
  notes = '';
  fuelLevel = 'FULL';
  submitting = false;
  submitted = false;
  startingRide = false;
  startError = '';

  photoSlots = ['Front', 'Rear', 'Left Side', 'Right Side', 'Odometer', 'Dashboard'];
  private photoFiles: (File | null)[] = [];

  fuelLevels = [
    { value: 'FULL', icon: '⛽', label: 'Full' },
    { value: 'THREE_QUARTER', icon: '🔋', label: '3/4' },
    { value: 'HALF', icon: '⚡', label: '1/2' },
    { value: 'QUARTER', icon: '🪫', label: '1/4' },
    { value: 'EMPTY', icon: '❌', label: 'Empty' }
  ];

  checklist = [
    { icon: '🏍️', label: 'Body Condition', desc: 'Check for dents, scratches, damage', checked: false },
    { icon: '💡', label: 'Headlights & Taillights', desc: 'All lights functional', checked: false },
    { icon: '🛞', label: 'Tyres', desc: 'Check pressure and tread depth', checked: false },
    { icon: '🪟', label: 'Mirrors & Glass', desc: 'No cracks or damage', checked: false },
    { icon: '🔧', label: 'Brakes', desc: 'Responsive and functional', checked: false },
    { icon: '🔑', label: 'Keys & Documents', desc: 'All accessories present', checked: false }
  ];

  get uploadedPhotoCount(): number {
    return this.uploadedPhotos.filter(p => p !== null).length;
  }

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private api: ApiService,
    private toast: ToastService
  ) {}

  ngOnInit(): void {
    this.bookingId = Number(this.route.snapshot.params['id']);
    const typeParam = this.route.snapshot.params['type']?.toUpperCase();
    this.type = typeParam === 'POST' ? 'POST' : 'PRE';
    this.uploadedPhotos = new Array(this.photoSlots.length).fill(null);
    this.photoFiles = new Array(this.photoSlots.length).fill(null);
  }

  onPhotoSelected(event: Event, index: number): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (!file) return;
    this.photoFiles[index] = file;
    const reader = new FileReader();
    reader.onload = (e) => { this.uploadedPhotos[index] = e.target?.result as string; };
    reader.readAsDataURL(file);
  }

  removePhoto(index: number, event: Event): void {
    event.preventDefault();
    this.uploadedPhotos[index] = null;
    this.photoFiles[index] = null;
  }

  submit(): void {
    if (this.uploadedPhotoCount < 2) return;
    this.submitting = true;

    const formData = new FormData();
    const flaggedItems = this.checklist.filter(item => item.checked).map(item => item.label);
    const compiledNotes = [
      this.notes.trim(),
      `Fuel level: ${this.fuelLevel}`,
      flaggedItems.length ? `Flagged items: ${flaggedItems.join(', ')}` : ''
    ].filter(Boolean).join('\n');

    formData.append('notes', compiledNotes);
    formData.append('damageFound', String(flaggedItems.length > 0));
    this.photoFiles.forEach((file, i) => {
      if (file) formData.append('files', file, `${this.photoSlots[i]}.jpg`);
    });

    this.api.submitInspection(this.bookingId, this.type, formData).subscribe({
      next: () => {
        this.submitting = false;
        this.submitted = true;
      },
      error: (err) => {
        this.submitting = false;
        this.toast.show(err?.error?.message || 'Failed to submit inspection.', 'error');
      }
    });
  }

  navigate(): void {
    if (!this.isPre) {
      this.router.navigate(['/bookings']);
      return;
    }

    this.startingRide = true;
    this.startError = '';
    this.api.startRide(this.bookingId).subscribe({
      next: () => {
        this.startingRide = false;
        this.toast.show('Ride started! Safe travels.', 'success');
        this.router.navigate(['/bookings', this.bookingId, 'ride']);
      },
      error: (err) => {
        this.startingRide = false;
        this.startError = err?.error?.message
          || 'Unable to start ride yet. You can start it from My Rentals once pickup time arrives.';
      }
    });
  }
}
