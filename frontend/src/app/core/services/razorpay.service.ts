import { Injectable, NgZone } from '@angular/core';
import { Observable, switchMap } from 'rxjs';
import { ApiService } from './api.service';
import { AuthService } from './auth.service';
import { Booking, PaymentOrderResponse } from '../models/models';

declare global {
  interface Window {
    Razorpay?: new (options: any) => any;
  }
}

export type PaymentFlowResult = 'verified' | 'dismissed';

@Injectable({ providedIn: 'root' })
export class RazorpayService {
  constructor(
    private api: ApiService,
    private auth: AuthService,
    private zone: NgZone
  ) {}

  payForBooking(booking: Booking): Observable<PaymentFlowResult> {
    return this.api.createPaymentOrder(booking.id).pipe(
      switchMap(order => this.openCheckoutModal(booking, order))
    );
  }

  private openCheckoutModal(
    booking: Booking,
    order: PaymentOrderResponse
  ): Observable<PaymentFlowResult> {
    return new Observable<PaymentFlowResult>(observer => {
      const RazorpayCtor = window.Razorpay;
      if (!RazorpayCtor) {
        observer.error(new Error('Razorpay checkout SDK is unavailable'));
        return;
      }

      const user = this.auth.currentUser;
      const options = {
        key: order.keyId,
        amount: Math.round(Number(order.amount) * 100),
        currency: order.currency || 'INR',
        name: 'Rently',
        description: `Booking ${booking.bookingCode} — ${booking.vehicle.brand} ${booking.vehicle.model}`,
        order_id: order.orderId,
        prefill: {
          name: user?.name || '',
          email: user?.email || '',
          contact: user?.phone || ''
        },
        theme: { color: '#6C5CE7' },
        handler: (response: {
          razorpay_order_id: string;
          razorpay_payment_id: string;
          razorpay_signature: string;
        }) => {
          this.zone.run(() => {
            this.api.verifyPayment({
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature
            }).subscribe({
              next: () => {
                observer.next('verified');
                observer.complete();
              },
              error: err => observer.error(err)
            });
          });
        },
        modal: {
          ondismiss: () => {
            this.zone.run(() => {
              observer.next('dismissed');
              observer.complete();
            });
          }
        }
      };

      const rzp = new RazorpayCtor(options);
      rzp.on('payment.failed', (failure: any) => {
        this.zone.run(() => {
          const msg = failure?.error?.description || 'Payment failed';
          observer.error(new Error(msg));
        });
      });
      rzp.open();
    });
  }
}
