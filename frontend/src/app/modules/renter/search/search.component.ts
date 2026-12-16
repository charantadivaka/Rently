import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ApiService } from '../../../core/services/api.service';
import { ToastService } from '../../../core/services/toast.service';
import { Vehicle } from '../../../core/models/models';

@Component({
  selector: 'app-search',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="search-page">
      <!-- Filters -->
      <div class="filter-bar">
        <div class="container">
          <div class="filters">
            <div class="filter-group">
              <label>Vehicle Type</label>
              <div class="type-chips">
                <button *ngFor="let t of types"
                        class="chip"
                        [class.active]="selectedType === t.value"
                        (click)="setType(t.value)">
                  {{ t.icon }} {{ t.label }}
                </button>
              </div>
            </div>

            <div class="filter-group price-range">
              <label>
                {{ priceFilterActive ? 'Price: ₹' + minPrice + '–₹' + maxPrice + '/hr' : 'Price: Any' }}
              </label>
              <div class="range-inputs">
                <input type="range" [(ngModel)]="minPrice" min="0" max="1000" step="50" (change)="onPriceChange()" />
                <input type="range" [(ngModel)]="maxPrice" min="100" max="5000" step="100" (change)="onPriceChange()" />
              </div>
            </div>

            <div class="filter-group">
              <label>Location</label>
              <div class="type-chips">
                <button type="button" class="chip" [class.active]="nearbyMode" (click)="searchNearby()" [disabled]="locating">
                  {{ locating ? '⏳ Locating...' : '📍 Near Me (' + nearbyRadius + ' km)' }}
                </button>
                <button *ngIf="nearbyMode" type="button" class="chip" (click)="exitNearbyMode()">
                  Show All
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- Results -->
      <div class="container results-container">
        <div class="results-header flex-between">
          <h2>{{ totalResults }} vehicles available</h2>
          <span class="sort-label">{{ nearbyMode ? 'Sorted by distance' : 'Sorted by rating' }}</span>
        </div>

        <div class="vehicles-grid" *ngIf="!loading">
          <div *ngFor="let v of vehicles" class="vehicle-card card">
            <div class="vehicle-image">
              <img [src]="getPrimaryImage(v)" [alt]="v.brand + ' ' + v.model" loading="lazy" />
              <span class="vehicle-type-badge">{{ v.vehicleType }}</span>
              <div class="vehicle-price">₹{{ v.basePricePerHour }}/hr</div>
            </div>
            <div class="vehicle-info">
              <div class="flex-between">
                <h3>{{ v.brand }} {{ v.model }}</h3>
                <div class="rating">
                  <span class="star">⭐</span>
                  <span>{{ v.avgRating || '—' }}</span>
                </div>
              </div>
              <p class="vehicle-meta">
                {{ v.year }} · {{ v.transmission }} · {{ v.fuelType }}
              </p>
              <p class="vehicle-location">📍 {{ v.locationAddress || 'Location TBD' }}</p>
              <div class="vehicle-stats">
                <span>🏍️ {{ v.totalTrips }} trips</span>
                <span>{{ v.seatingCapacity }} seats</span>
              </div>
              <a [routerLink]="['/vehicles', v.id]" class="btn btn-primary btn-sm" style="width:100%; margin-top:14px; text-align:center;">
                View Details →
              </a>
            </div>
          </div>
        </div>

        <!-- Loading -->
        <div *ngIf="loading" class="loading-grid">
          <div *ngFor="let i of [1,2,3,4,5,6]" class="skeleton-card"></div>
        </div>

        <!-- Empty -->
        <div *ngIf="!loading && vehicles.length === 0" class="empty-state">
          <span>🔍</span>
          <p>No vehicles found for your filters.</p>
          <button class="btn btn-ghost" (click)="clearFilters()">Clear Filters</button>
        </div>

        <!-- Pagination -->
        <div class="pagination" *ngIf="totalPages > 1">
          <button class="btn btn-ghost btn-sm" [disabled]="currentPage === 0" (click)="goPage(currentPage - 1)">
            ← Prev
          </button>
          <span>Page {{ currentPage + 1 }} of {{ totalPages }}</span>
          <button class="btn btn-ghost btn-sm" [disabled]="currentPage >= totalPages - 1" (click)="goPage(currentPage + 1)">
            Next →
          </button>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .search-page { min-height: 100vh; }

    .filter-bar {
      background: var(--bg-surface);
      border-bottom: 1px solid var(--glass-border);
      padding: 20px 0; position: sticky; top: 65px; z-index: 50;
    }

    .filters { display: flex; align-items: center; gap: 32px; flex-wrap: wrap; }
    .filter-group label { font-size: 0.8rem; color: var(--text-secondary); margin-bottom: 8px; display: block; }

    .type-chips { display: flex; gap: 8px; flex-wrap: wrap; }
    .chip {
      padding: 6px 14px; border-radius: var(--radius-full); font-size: 0.85rem;
      background: var(--bg-elevated); border: 1px solid var(--glass-border);
      color: var(--text-secondary); cursor: pointer; transition: all var(--transition);
    }
    .chip.active, .chip:hover { background: var(--primary); border-color: var(--primary); color: #fff; }

    .range-inputs { display: flex; flex-direction: column; gap: 4px; }
    .range-inputs input[type=range] { accent-color: var(--primary); width: 180px; }

    .results-container { padding-top: 32px; padding-bottom: 48px; }
    .results-header { margin-bottom: 24px; }
    .results-header h2 { font-size: 1.2rem; }
    .sort-label { color: var(--text-secondary); font-size: 0.875rem; }

    .vehicles-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
      gap: 24px;
    }

    .vehicle-card { padding: 0; overflow: hidden; }
    .vehicle-image { position: relative; height: 200px; overflow: hidden; }
    .vehicle-image img { width: 100%; height: 100%; object-fit: cover; transition: transform var(--transition-slow); }
    .vehicle-card:hover .vehicle-image img { transform: scale(1.05); }

    .vehicle-type-badge {
      position: absolute; top: 12px; left: 12px;
      background: rgba(0,0,0,0.6); backdrop-filter: blur(8px);
      color: #fff; padding: 4px 10px; border-radius: var(--radius-full);
      font-size: 0.75rem; font-weight: 600;
    }
    .vehicle-price {
      position: absolute; bottom: 12px; right: 12px;
      background: var(--primary); color: #fff;
      padding: 4px 12px; border-radius: var(--radius-full);
      font-weight: 700; font-size: 0.9rem;
    }

    .vehicle-info { padding: 20px; }
    .vehicle-info h3 { font-size: 1.05rem; margin-bottom: 4px; }
    .vehicle-meta, .vehicle-location { font-size: 0.825rem; color: var(--text-secondary); margin: 4px 0; }
    .vehicle-stats { display: flex; gap: 16px; font-size: 0.8rem; color: var(--text-muted); margin-top: 10px; }

    .rating { display: flex; align-items: center; gap: 4px; font-size: 0.875rem; }

    .skeleton-card {
      height: 340px; border-radius: var(--radius-lg);
      background: linear-gradient(90deg, var(--bg-card) 25%, var(--bg-elevated) 50%, var(--bg-card) 75%);
      background-size: 200% 100%;
      animation: shimmer 1.5s infinite;
    }
    @keyframes shimmer { to { background-position: -200% 0; } }

    .empty-state {
      text-align: center; padding: 80px 20px;
      display: flex; flex-direction: column; align-items: center; gap: 16px;
      color: var(--text-secondary);
    }
    .empty-state span { font-size: 4rem; }

    .pagination {
      display: flex; align-items: center; justify-content: center;
      gap: 16px; margin-top: 40px;
    }
    .pagination span { color: var(--text-secondary); font-size: 0.875rem; }
  `]
})
export class SearchComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);

  vehicles: Vehicle[] = [];
  allNearbyVehicles: Vehicle[] = [];
  loading = true;
  locating = false;
  nearbyMode = false;
  nearbyRadius = 15;
  totalResults = 0;
  totalPages = 1;
  currentPage = 0;
  selectedType: string | null = null;
  minPrice = 0;
  maxPrice = 5000;
  priceFilterActive = false;

  types = [
    { value: null, label: 'All', icon: '🚗' },
    { value: 'BIKE', label: 'Bike', icon: '🏍️' },
    { value: 'SCOOTER', label: 'Scooter', icon: '🛵' },
    { value: 'CAR', label: 'Car', icon: '🚗' },
    { value: 'SUV', label: 'SUV', icon: '🚙' },
    { value: 'EV', label: 'EV', icon: '⚡' }
  ];

  private readonly validTypes = new Set(['BIKE', 'SCOOTER', 'CAR', 'SUV', 'EV']);

  constructor(
    private api: ApiService,
    private route: ActivatedRoute,
    private toast: ToastService
  ) {}

  ngOnInit(): void {
    this.route.queryParams
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(params => {
        const rawType = typeof params['type'] === 'string' ? params['type'].toUpperCase() : null;
        this.selectedType = rawType && this.validTypes.has(rawType) ? rawType : null;
        this.currentPage = 0;
        this.applyFilters();
      });
  }

  applyFilters(): void {
    if (this.nearbyMode) {
      this.filterNearbyResults();
    } else {
      this.search();
    }
  }

  onPriceChange(): void {
    this.priceFilterActive = true;
    this.currentPage = 0;
    this.applyFilters();
  }

  search(): void {
    this.loading = true;
    this.api.searchVehicles({
      type: this.selectedType ?? undefined,
      minPrice: this.priceFilterActive && this.minPrice > 0 ? this.minPrice : undefined,
      maxPrice: this.priceFilterActive ? this.maxPrice : undefined,
      page: this.currentPage,
      size: 12
    }).subscribe({
      next: page => {
        this.vehicles = page.content;
        this.totalResults = page.totalElements;
        this.totalPages = page.totalPages;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  searchNearby(): void {
    if (!('geolocation' in navigator)) {
      this.toast.show('Geolocation is not supported by your browser.', 'error');
      return;
    }

    this.locating = true;
    this.loading = true;
    navigator.geolocation.getCurrentPosition(
      pos => {
        this.api.getNearbyVehicles(pos.coords.latitude, pos.coords.longitude, this.nearbyRadius).subscribe({
          next: list => {
            this.locating = false;
            this.nearbyMode = true;
            this.allNearbyVehicles = list;
            this.filterNearbyResults();
            this.loading = false;
          },
          error: () => {
            this.locating = false;
            this.loading = false;
          }
        });
      },
      () => {
        this.locating = false;
        this.loading = false;
        this.toast.show('Location access denied. Showing all matching vehicles.', 'info');
        this.search();
      },
      { timeout: 8000 }
    );
  }

  private filterNearbyResults(): void {
    const filtered = this.allNearbyVehicles.filter(v => {
      const matchesType = !this.selectedType || v.vehicleType === this.selectedType;
      const matchesMin = !this.priceFilterActive || !this.minPrice || v.basePricePerHour >= this.minPrice;
      const matchesMax = !this.priceFilterActive || v.basePricePerHour <= this.maxPrice;
      return matchesType && matchesMin && matchesMax;
    });
    this.vehicles = filtered;
    this.totalResults = filtered.length;
    this.totalPages = 1;
    this.currentPage = 0;
  }

  exitNearbyMode(): void {
    this.nearbyMode = false;
    this.allNearbyVehicles = [];
    this.currentPage = 0;
    this.search();
  }

  setType(type: string | null): void {
    this.selectedType = type;
    this.currentPage = 0;
    this.applyFilters();
  }

  goPage(page: number): void { this.currentPage = page; this.search(); }

  clearFilters(): void {
    this.selectedType = null;
    this.minPrice = 0;
    this.maxPrice = 5000;
    this.priceFilterActive = false;
    this.nearbyMode = false;
    this.allNearbyVehicles = [];
    this.currentPage = 0;
    this.search();
  }

  getPrimaryImage(v: Vehicle): string {
    return v.mediaList?.find(m => m.primary)?.url
      || v.mediaList?.[0]?.url
      || 'assets/default-vehicle.png';
  }
}
