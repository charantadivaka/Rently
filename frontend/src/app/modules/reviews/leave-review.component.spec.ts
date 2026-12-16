import '@angular/compiler';
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { resolveReviewOptions } from './leave-review.component';
import { Booking } from '../../core/models/models';

const sampleBooking: Booking = {
  id: 42,
  bookingCode: 'RNT-42',
  status: 'COMPLETED',
  startTime: '2026-04-10T10:00:00',
  endTime: '2026-04-10T14:00:00',
  totalHours: 4,
  baseAmount: 400,
  platformFee: 60,
  securityDeposit: 500,
  totalAmount: 960,
  hasReviewed: false,
  hasReviewedVehicle: true,
  hasReviewedUser: false,
  vehicle: { id: 9, brand: 'Royal Enfield', model: 'Classic 350', vehicleType: 'BIKE' },
  owner: { id: 1, name: 'Arjun', avgRating: 4.9 },
  renter: { id: 2, name: 'Riya', avgRating: 4.8 }
};

describe('LeaveReviewComponent role & split flag resolution', () => {
  it('offers only OWNER_TO_RENTER for booking owners', () => {
    const opts = resolveReviewOptions(sampleBooking, 1);
    assert.equal(opts.length, 1);
    assert.equal(opts[0].value, 'OWNER_TO_RENTER');
    assert.equal(opts[0].disabled, false);
  });

  it('disables already-reviewed vehicle target and exposes unreviewed owner target for renters', () => {
    const opts = resolveReviewOptions(sampleBooking, 2);
    assert.equal(opts.length, 2);
    assert.equal(opts[0].value, 'RENTER_TO_VEHICLE');
    assert.equal(opts[0].disabled, true);
    assert.equal(opts[1].value, 'RENTER_TO_OWNER');
    assert.equal(opts[1].disabled, false);
  });
});
