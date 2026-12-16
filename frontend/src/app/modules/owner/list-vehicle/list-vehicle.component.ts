import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../../../environments/environment';

interface VehicleForm {
  vehicleType: string;
  brand: string;
  model: string;
  year: number;
  color: string;
  licensePlate: string;
  fuelType: string;
  transmission: string;
  seatingCapacity: number;
  basePricePerHour: number;
  securityDeposit: number;
  locationAddress: string;
  locationLat: number | null;
  locationLng: number | null;
  description: string;
}

@Component({
  selector: 'app-list-vehicle',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="list-page">
      <div class="container">

        <div class="page-header animate-fade-up">
          <div>
            <h1>🚗 List Your Vehicle</h1>
            <p class="subtitle">Start earning by sharing your vehicle with verified renters.</p>
          </div>
        </div>

        <!-- Progress Steps -->
        <div class="progress-steps">
          <div *ngFor="let step of steps; let i = index"
               class="step" [class.active]="currentStep === i" [class.done]="currentStep > i">
            <div class="step-circle">{{ currentStep > i ? '✓' : (i + 1) }}</div>
            <span>{{ step }}</span>
          </div>
        </div>

        <form (ngSubmit)="submit()" #listForm="ngForm" class="list-form" *ngIf="!submitted">

          <!-- Step 1: Basic Info -->
          <div class="form-step card animate-fade-up" *ngIf="currentStep === 0">
            <h2>Vehicle Details</h2>

            <div class="form-group">
              <label class="form-label">Vehicle Type</label>
              <div class="type-selector">
                <button *ngFor="let t of vehicleTypes" type="button"
                        class="type-btn" [class.selected]="form.vehicleType === t.value"
                        (click)="form.vehicleType = t.value">
                  {{ t.icon }} {{ t.label }}
                </button>
              </div>
            </div>

            <div class="grid-2">
              <div class="form-group">
                <label class="form-label">Brand *</label>
                <input type="text" class="form-input" placeholder="e.g. Royal Enfield"
                       [(ngModel)]="form.brand" name="brand" required />
              </div>
              <div class="form-group">
                <label class="form-label">Model *</label>
                <input type="text" class="form-input" placeholder="e.g. Classic 350"
                       [(ngModel)]="form.model" name="model" required />
              </div>
              <div class="form-group">
                <label class="form-label">Year *</label>
                <input type="number" class="form-input" placeholder="2022"
                       [(ngModel)]="form.year" name="year" min="2000" [max]="maxYear" required />
              </div>
              <div class="form-group">
                <label class="form-label">Color</label>
                <input type="text" class="form-input" placeholder="Black"
                       [(ngModel)]="form.color" name="color" />
              </div>
              <div class="form-group">
                <label class="form-label">License Plate *</label>
                <input type="text" class="form-input" placeholder="KA01AB1234"
                       [(ngModel)]="form.licensePlate" name="licensePlate" required />
              </div>
              <div class="form-group">
                <label class="form-label">Seating Capacity</label>
                <input type="number" class="form-input" placeholder="2"
                       [(ngModel)]="form.seatingCapacity" name="seatingCapacity" min="1" max="9" />
              </div>
            </div>

            <div class="grid-2">
              <div class="form-group">
                <label class="form-label">Fuel Type</label>
                <select class="form-input" [(ngModel)]="form.fuelType" name="fuelType">
                  <option value="PETROL">Petrol</option>
                  <option value="DIESEL">Diesel</option>
                  <option value="ELECTRIC">Electric</option>
                  <option value="CNG">CNG</option>
                </select>
              </div>
              <div class="form-group">
                <label class="form-label">Transmission</label>
                <select class="form-input" [(ngModel)]="form.transmission" name="transmission">
                  <option value="MANUAL">Manual</option>
                  <option value="AUTOMATIC">Automatic</option>
                </select>
              </div>
            </div>

            <div class="form-group">
              <label class="form-label">Description</label>
              <textarea class="form-input" rows="4"
                        placeholder="Tell renters about your vehicle — condition, features, special notes..."
                        [(ngModel)]="form.description" name="description"></textarea>
            </div>

            <div class="step-actions">
              <button type="button" class="btn btn-primary"
                      (click)="nextStep()"
                      [disabled]="!form.brand.trim() || !form.model.trim() || !form.licensePlate.trim() || !form.year || form.year < 2000 || form.year > maxYear || !form.vehicleType">
                Continue →
              </button>
            </div>
          </div>

          <!-- Step 2: Pricing & Location -->
          <div class="form-step card animate-fade-up" *ngIf="currentStep === 1">
            <h2>Pricing & Location</h2>

            <div class="grid-2">
              <div class="form-group">
                <label class="form-label">Base Price Per Hour (₹) *</label>
                <input type="number" class="form-input" placeholder="150"
                       [(ngModel)]="form.basePricePerHour" name="basePrice" min="10" required />
                <small class="hint">Weekend surge of 15% will be added automatically</small>
              </div>
              <div class="form-group">
                <label class="form-label">Security Deposit (₹)</label>
                <input type="number" class="form-input" placeholder="2000"
                       [(ngModel)]="form.securityDeposit" name="deposit" min="0" />
              </div>
            </div>

            <div class="form-group">
              <label class="form-label">Pickup Location Address *</label>
              <input type="text" class="form-input" placeholder="123, MG Road, Bangalore"
                     [(ngModel)]="form.locationAddress" name="location" required />
            </div>

            <div class="location-detect">
              <button type="button" class="btn btn-ghost btn-sm" (click)="detectLocation()">
                📍 Use My Current Location
              </button>
              <span *ngIf="form.locationLat" class="location-detected">
                ✅ Location detected: {{ form.locationLat.toFixed(4) }}, {{ form.locationLng?.toFixed(4) }}
              </span>
            </div>

            <!-- Pricing Preview -->
            <div class="pricing-preview card" *ngIf="form.basePricePerHour">
              <h4>💰 Earnings Preview</h4>
              <div class="pricing-rows">
                <div class="pricing-row">
                  <span>Base rate (per hour)</span>
                  <span>₹{{ form.basePricePerHour }}</span>
                </div>
                <div class="pricing-row">
                  <span>Weekend rate (per hour)</span>
                  <span>₹{{ (form.basePricePerHour * 1.15).toFixed(0) }}</span>
                </div>
                <div class="pricing-row highlight">
                  <span>You earn per hour (after 15% platform fee)</span>
                  <span>₹{{ (form.basePricePerHour * 0.85).toFixed(0) }}</span>
                </div>
              </div>
            </div>

            <div class="step-actions">
              <button type="button" class="btn btn-ghost" (click)="prevStep()">← Back</button>
              <button type="button" class="btn btn-primary"
                      (click)="nextStep()" [disabled]="!form.basePricePerHour || form.basePricePerHour < 10 || !form.locationAddress.trim()">
                Continue →
              </button>
            </div>
          </div>

          <!-- Step 3: Photos -->
          <div class="form-step card animate-fade-up" *ngIf="currentStep === 2">
            <h2>Upload Photos</h2>
            <p class="step-desc">Add at least 3 clear photos to attract more renters.</p>

            <div class="photo-upload-area">
              <label class="upload-zone" for="vehicle-photos">
                <input id="vehicle-photos" type="file" multiple
                       accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp"
                       (change)="onPhotosSelected($event)" style="display:none" />
                <span class="upload-icon">📸</span>
                <strong>Click to upload photos</strong>
                <small>JPG, PNG accepted. Min 3 photos required.</small>
              </label>

              <div class="photos-preview" *ngIf="photoFiles.length > 0">
                <div *ngFor="let p of photoFiles; let i = index" class="preview-wrap">
                  <img [src]="p.preview" class="preview-img" />
                  <button type="button" class="remove-photo" (click)="removePhoto(i)">✕</button>
                  <label class="primary-label">
                    <input type="radio" name="primaryPhoto" [checked]="i === primaryIndex" (change)="primaryIndex = i" />
                    Primary
                  </label>
                </div>
              </div>
            </div>

            <div *ngIf="photoFiles.length > 0 && photoFiles.length < 3" class="alert-error">
              Please upload at least {{ 3 - photoFiles.length }} more photo(s) ({{ photoFiles.length }}/3).
            </div>
            <div *ngIf="submitError" class="alert-error">{{ submitError }}</div>

            <div class="step-actions">
              <button type="button" class="btn btn-ghost" (click)="prevStep()">← Back</button>
              <button type="submit" class="btn btn-primary"
                      [disabled]="submitting || photoFiles.length < 3">
                <span *ngIf="submitting" class="spinner-sm"></span>
                {{ submitting ? 'Listing...' : '🚀 List My Vehicle' }}
              </button>
            </div>
          </div>
        </form>

        <!-- Success -->
        <div class="success-card card animate-fade-up" *ngIf="submitted">
          <span class="success-icon">🎉</span>
          <h3>Vehicle Listed Successfully!</h3>
          <p>Your vehicle is now live on Rently. Renters can find and book it right away.</p>
          <div class="success-actions">
            <a routerLink="/owner/dashboard" class="btn btn-primary">View Dashboard →</a>
            <button class="btn btn-ghost" (click)="resetForm()">List Another</button>
          </div>
        </div>

      </div>
    </div>
  `,
  styles: [`
    .list-page { padding: 40px 0 80px; min-height: 100vh; }
    .page-header { margin-bottom: 36px; }
    .page-header h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin-bottom: 6px; }
    .subtitle { color: var(--text-secondary); }

    /* Progress Steps */
    .progress-steps {
      display: flex; align-items: center; gap: 0; margin-bottom: 40px;
    }
    .step {
      display: flex; align-items: center; gap: 10px; flex: 1;
      font-size: 0.85rem; color: var(--text-muted);
    }
    .step:not(:last-child)::after {
      content: ''; flex: 1; height: 2px; background: var(--bg-elevated); margin: 0 12px;
    }
    .step.active { color: var(--primary-light); }
    .step.done { color: var(--success); }
    .step-circle {
      width: 28px; height: 28px; border-radius: 50%; flex-shrink: 0;
      background: var(--bg-elevated); border: 2px solid var(--glass-border);
      display: flex; align-items: center; justify-content: center;
      font-size: 0.75rem; font-weight: 700;
    }
    .step.active .step-circle { background: var(--primary); border-color: var(--primary); color: #fff; }
    .step.done .step-circle { background: var(--success); border-color: var(--success); color: #fff; }

    /* Form */
    .list-form { max-width: 800px; margin: 0 auto; }
    .form-step { padding: 36px; margin-bottom: 24px; }
    .form-step h2 { font-size: 1.3rem; margin-bottom: 24px; }
    .step-desc { color: var(--text-secondary); font-size: 0.875rem; margin-bottom: 24px; }

    /* Type Selector */
    .type-selector { display: flex; gap: 10px; flex-wrap: wrap; margin-bottom: 4px; }
    .type-btn {
      padding: 10px 18px; border-radius: var(--radius-full); cursor: pointer;
      background: var(--bg-elevated); border: 1px solid var(--glass-border);
      color: var(--text-secondary); font-size: 0.9rem; transition: all var(--transition);
    }
    .type-btn.selected { background: var(--primary); border-color: var(--primary); color: #fff; }
    .type-btn:hover:not(.selected) { border-color: var(--primary); color: var(--primary-light); }

    .hint { font-size: 0.75rem; color: var(--text-muted); margin-top: 4px; display: block; }

    /* Location */
    .location-detect { display: flex; align-items: center; gap: 12px; margin-top: -8px; margin-bottom: 20px; }
    .location-detected { font-size: 0.8rem; color: var(--success); }

    /* Pricing Preview */
    .pricing-preview { margin-top: 24px; padding: 20px; }
    .pricing-preview h4 { font-size: 0.95rem; margin-bottom: 16px; }
    .pricing-rows { display: flex; flex-direction: column; gap: 10px; }
    .pricing-row { display: flex; justify-content: space-between; font-size: 0.875rem; color: var(--text-secondary); }
    .pricing-row.highlight { color: var(--success); font-weight: 700; border-top: 1px solid var(--glass-border); padding-top: 10px; }

    /* Photo Upload */
    .photo-upload-area { display: flex; flex-direction: column; gap: 20px; }
    .upload-zone {
      border: 2px dashed var(--glass-border); border-radius: var(--radius-lg);
      padding: 48px; text-align: center; cursor: pointer;
      display: flex; flex-direction: column; align-items: center; gap: 8px;
      transition: all var(--transition);
    }
    .upload-zone:hover { border-color: var(--primary); background: rgba(108,99,255,0.03); }
    .upload-icon { font-size: 3rem; }
    .upload-zone strong { font-size: 1rem; }
    .upload-zone small { color: var(--text-muted); font-size: 0.8rem; }

    .photos-preview { display: flex; gap: 12px; flex-wrap: wrap; }
    .preview-wrap { position: relative; }
    .preview-img { width: 120px; height: 90px; object-fit: cover; border-radius: var(--radius-md); }
    .remove-photo {
      position: absolute; top: -8px; right: -8px;
      width: 22px; height: 22px; border-radius: 50%;
      background: var(--danger); color: #fff; border: none;
      cursor: pointer; font-size: 0.75rem; display: flex; align-items: center; justify-content: center;
    }
    .primary-label {
      display: block; font-size: 0.7rem; color: var(--text-secondary); text-align: center;
      margin-top: 4px; cursor: pointer;
    }

    /* Actions */
    .step-actions { display: flex; gap: 12px; justify-content: flex-end; margin-top: 28px; }

    .alert-error {
      background: rgba(231,76,60,0.1); border: 1px solid rgba(231,76,60,0.3);
      color: var(--danger); border-radius: var(--radius-sm); padding: 10px 14px;
      font-size: 0.875rem; margin-top: 16px;
    }

    /* Success */
    .success-card {
      text-align: center; padding: 60px; max-width: 500px; margin: 0 auto;
      display: flex; flex-direction: column; align-items: center; gap: 16px;
    }
    .success-icon { font-size: 4rem; }
    .success-card h3 { font-size: 1.5rem; }
    .success-card p { color: var(--text-secondary); line-height: 1.6; }
    .success-actions { display: flex; gap: 12px; }

    .spinner-sm {
      width: 16px; height: 16px; border: 2px solid rgba(255,255,255,0.3);
      border-top-color: #fff; border-radius: 50%; animation: spin 0.8s linear infinite;
      display: inline-block;
    }
  `]
})
export class ListVehicleComponent {
  readonly maxYear = new Date().getFullYear() + 1;
  currentStep = 0;
  submitted = false;
  submitting = false;
  submitError = '';
  primaryIndex = 0;

  form: VehicleForm = {
    vehicleType: 'BIKE',
    brand: '',
    model: '',
    year: new Date().getFullYear(),
    color: '',
    licensePlate: '',
    fuelType: 'PETROL',
    transmission: 'MANUAL',
    seatingCapacity: 2,
    basePricePerHour: 0,
    securityDeposit: 0,
    locationAddress: '',
    locationLat: null,
    locationLng: null,
    description: ''
  };

  steps = ['Vehicle Info', 'Pricing & Location', 'Photos'];
  photoFiles: { file: File; preview: string }[] = [];

  vehicleTypes = [
    { value: 'BIKE', icon: '🏍️', label: 'Bike' },
    { value: 'SCOOTER', icon: '🛵', label: 'Scooter' },
    { value: 'CAR', icon: '🚗', label: 'Car' },
    { value: 'SUV', icon: '🚙', label: 'SUV' },
    { value: 'EV', icon: '⚡', label: 'EV' }
  ];

  constructor(private http: HttpClient) {}

  nextStep(): void { if (this.currentStep < 2) this.currentStep++; }
  prevStep(): void { if (this.currentStep > 0) this.currentStep--; }

  detectLocation(): void {
    if ('geolocation' in navigator) {
      navigator.geolocation.getCurrentPosition(pos => {
        this.form.locationLat = pos.coords.latitude;
        this.form.locationLng = pos.coords.longitude;
      });
    }
  }

  onPhotosSelected(event: Event): void {
    const files = Array.from((event.target as HTMLInputElement).files || []);
    files.forEach(file => {
      const reader = new FileReader();
      reader.onload = (e) => {
        this.photoFiles.push({ file, preview: e.target?.result as string });
      };
      reader.readAsDataURL(file);
    });
  }

  removePhoto(index: number): void {
    this.photoFiles.splice(index, 1);
    if (this.primaryIndex >= this.photoFiles.length) this.primaryIndex = 0;
  }

  submit(): void {
    if (this.photoFiles.length < 3) {
      this.submitError = 'Please upload at least 3 vehicle photos.';
      return;
    }
    this.submitting = true;
    this.submitError = '';

    const formData = new FormData();
    Object.entries(this.form).forEach(([k, v]) => {
      if (v !== null && v !== undefined) formData.append(k, String(v));
    });
    this.photoFiles.forEach(p => {
      formData.append('images', p.file);
    });
    formData.append('primaryIndex', String(this.primaryIndex));

    this.http.post(`${environment.apiUrl}/vehicles`, formData).subscribe({
      next: () => {
        this.submitting = false;
        this.submitted = true;
      },
      error: (err) => {
        this.submitting = false;
        this.submitError = err?.error?.message || 'Failed to list vehicle. Please try again.';
      }
    });
  }

  resetForm(): void {
    this.submitted = false;
    this.currentStep = 0;
    this.photoFiles = [];
    this.form = {
      vehicleType: 'BIKE', brand: '', model: '',
      year: new Date().getFullYear(), color: '', licensePlate: '',
      fuelType: 'PETROL', transmission: 'MANUAL', seatingCapacity: 2,
      basePricePerHour: 0, securityDeposit: 0, locationAddress: '',
      locationLat: null, locationLng: null, description: ''
    };
  }
}
