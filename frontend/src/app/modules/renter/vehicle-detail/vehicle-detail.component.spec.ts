import '@angular/compiler';
import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import { of, throwError } from 'rxjs';
import { VehicleDetailComponent } from './vehicle-detail.component';
import { Vehicle } from '../../../core/models/models';

function nextWeekday(dayOfWeek: number): Date {
  const now = new Date();
  const base = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 2, 10, 0, 0, 0);
  while (base.getDay() !== dayOfWeek) {
    base.setDate(base.getDate() + 1);
  }
  return base;
}

function toPickerValue(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

describe('VehicleDetailComponent booking pricing & validation', () => {
  let component: VehicleDetailComponent;
  let createdPayloads: any[];

  const sampleVehicle: Vehicle = {
    id: 5,
    owner: { id: 2, name: 'Owner', email: 'owner@test.com', role: 'OWNER', aadhaarVerified: true, dlVerified: true },
    vehicleType: 'BIKE',
    brand: 'Royal Enfield',
    model: 'Classic 350',
    year: 2024,
    color: 'Black',
    basePricePerHour: 200,
    securityDeposit: 1000,
    locationAddress: 'MG Road',
    locationLat: 12.97,
    locationLng: 77.59,
    fuelType: 'PETROL',
    transmission: 'MANUAL',
    seatingCapacity: 2,
    description: 'Clean bike',
    available: true,
    avgRating: 4.8,
    totalTrips: 12,
    mediaList: []
  };

  beforeEach(() => {
    createdPayloads = [];
    const mockRoute = { snapshot: { params: { id: '5' } } };
    const mockApi = {
      getVehicle: () => of(sampleVehicle),
      createBooking: (payload: any) => {
        createdPayloads.push(payload);
        return of({ id: 99, bookingCode: 'RNT-99', vehicle: { brand: 'Royal Enfield', model: 'Classic 350' } });
      }
    };
    const mockAuth = { isLoggedIn: true };
    const mockRazorpay = { payForBooking: () => of('verified') };
    const mockToast = { show: () => {} };
    const mockRouter = { navigate: () => Promise.resolve(true), url: '/vehicles/5' };

    component = new VehicleDetailComponent(
      mockRoute as any,
      mockApi as any,
      mockAuth as any,
      mockRazorpay as any,
      mockToast as any,
      mockRouter as any
    );
    component.vehicle = sampleVehicle;
  });

  it('computes weekday pricing accurately without weekend surge', () => {
    const tuesdayStart = nextWeekday(2); // Tuesday
    const tuesdayEnd = new Date(tuesdayStart.getTime() + 4 * 3600000);
    component.startTime = toPickerValue(tuesdayStart);
    component.endTime = toPickerValue(tuesdayEnd);

    assert.equal(component.hasValidTimeRange, true);
    assert.equal(component.estimatedHours, 4);
    assert.equal(component.surgeApplied, false);
    assert.equal(component.baseSubtotal, 800);
    assert.equal(component.baseAmount, 800);
    assert.equal(component.surgeAmount, 0);
    assert.equal(component.platformFee, 120);
    assert.equal(component.totalAmount, 1920); // 800 + 120 + 1000 deposit
  });

  it('applies 15% weekend surge when either start or end falls on Saturday/Sunday', () => {
    const fridayLate = nextWeekday(5); // Friday
    const saturdayEnd = new Date(fridayLate.getTime() + 24 * 3600000); // Saturday
    component.startTime = toPickerValue(fridayLate);
    component.endTime = toPickerValue(saturdayEnd);

    assert.equal(component.surgeApplied, true);
    assert.equal(component.baseSubtotal, 4800);
    assert.equal(component.surgeAmount, 720);
    assert.equal(component.baseAmount, 5520);
    assert.equal(component.platformFee, 828);
    assert.equal(component.totalAmount, 7348);
  });

  it('rejects invalid ranges when endTime <= startTime', () => {
    const start = nextWeekday(3);
    component.startTime = toPickerValue(start);
    component.endTime = toPickerValue(start);

    assert.equal(component.hasValidTimeRange, false);
    assert.equal(component.timeRangeError, 'Return time must be after pickup time.');

    component.book();
    assert.equal(createdPayloads.length, 0);
  });

  it('submits LocalDateTime-compatible timestamp without trailing Z', () => {
    const start = nextWeekday(3);
    const end = new Date(start.getTime() + 2 * 3600000);
    component.startTime = toPickerValue(start);
    component.endTime = toPickerValue(end);

    component.book();

    assert.equal(createdPayloads.length, 1);
    assert.equal(createdPayloads[0].startTime.endsWith('Z'), false);
    assert.match(createdPayloads[0].startTime, /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:00$/);
    assert.match(createdPayloads[0].endTime, /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:00$/);
  });

  it('applies 15% weekend surge for multi-day Friday to Monday rentals', () => {
    const fridayStart = nextWeekday(5); // Friday
    const mondayEnd = new Date(fridayStart.getTime() + 72 * 3600000); // Monday
    component.startTime = toPickerValue(fridayStart);
    component.endTime = toPickerValue(mondayEnd);

    assert.equal(component.surgeApplied, true);
    assert.equal(component.baseSubtotal, 14400);
    assert.equal(component.surgeAmount, 2160);
    assert.equal(component.baseAmount, 16560);
  });

  it('exits skeleton and shows error state when vehicle load fails', () => {
    const errorComp = new VehicleDetailComponent(
      { snapshot: { params: { id: '999' } } } as any,
      {
        getVehicle: () => throwError(() => new Error('404')),
        getVehicleReviews: () => of({ content: [] }),
        getVehicleAvailability: () => of([])
      } as any,
      { isLoggedIn: false } as any,
      {} as any,
      { show: () => {} } as any,
      { navigate: () => Promise.resolve(true), url: '/vehicles/999' } as any
    );

    errorComp.ngOnInit();

    assert.equal(errorComp.vehicleLoading, false);
    assert.equal(errorComp.vehicleLoadError, 'Vehicle not found or unavailable.');
  });
});
