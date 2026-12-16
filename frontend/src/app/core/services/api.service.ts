import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  Booking, BookingStatus, ChatRoom, KycDocument, Message, PageResponse,
  SosEvent, Vehicle, VehicleAvailabilityBlock, GpsPing, User,
  ReviewRequest, ReviewItem, DisputeRequest, DisputeResponse,
  PaymentOrderResponse, PaymentVerifyRequest, OwnerAnalytics
} from '../models/models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly BASE = environment.apiUrl;

  constructor(private http: HttpClient) {}

  // ── Vehicles ──────────────────────────────────────────────
  searchVehicles(params: { type?: string; minPrice?: number; maxPrice?: number; page?: number; size?: number }): Observable<PageResponse<Vehicle>> {
    let p = new HttpParams();
    Object.entries(params).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') p = p.set(k, v); });
    return this.http.get<PageResponse<Vehicle>>(`${this.BASE}/vehicles/search`, { params: p });
  }

  getNearbyVehicles(lat: number, lng: number, radius = 10): Observable<Vehicle[]> {
    const params = new HttpParams().set('lat', lat).set('lng', lng).set('radius', radius);
    return this.http.get<Vehicle[]>(`${this.BASE}/vehicles/nearby`, { params });
  }

  getVehicle(id: number): Observable<Vehicle> {
    return this.http.get<Vehicle>(`${this.BASE}/vehicles/${id}`);
  }

  getMyVehicles(): Observable<Vehicle[]> {
    return this.http.get<Vehicle[]>(`${this.BASE}/vehicles/my`);
  }

  toggleVehicleAvailability(id: number, available: boolean): Observable<Vehicle> {
    const params = new HttpParams().set('available', available);
    return this.http.patch<Vehicle>(`${this.BASE}/vehicles/${id}/availability`, {}, { params });
  }

  deleteVehicle(id: number): Observable<void> {
    return this.http.delete<void>(`${this.BASE}/vehicles/${id}`);
  }

  getVehicleAvailability(id: number): Observable<VehicleAvailabilityBlock[]> {
    return this.http.get<VehicleAvailabilityBlock[]>(`${this.BASE}/vehicles/${id}/availability`);
  }

  blockVehicleAvailability(id: number, from: string, to: string, reason?: string): Observable<VehicleAvailabilityBlock> {
    let params = new HttpParams().set('from', from).set('to', to);
    if (reason) {
      params = params.set('reason', reason);
    }
    return this.http.post<VehicleAvailabilityBlock>(`${this.BASE}/vehicles/${id}/block`, {}, { params });
  }

  // ── Bookings ──────────────────────────────────────────────
  createBooking(payload: {
    vehicleId: number;
    startTime: string;
    endTime: string;
    pickupLocation?: string;
  }): Observable<Booking> {
    return this.http.post<Booking>(`${this.BASE}/bookings`, payload);
  }

  getBookingById(id: number): Observable<Booking> {
    return this.http.get<Booking>(`${this.BASE}/bookings/${id}`);
  }

  confirmBooking(id: number): Observable<Booking> {
    return this.http.put<Booking>(`${this.BASE}/bookings/${id}/confirm`, {});
  }

  startRide(id: number): Observable<Booking> {
    return this.http.put<Booking>(`${this.BASE}/bookings/${id}/start`, {});
  }

  completeRide(id: number): Observable<Booking> {
    return this.http.put<Booking>(`${this.BASE}/bookings/${id}/complete`, {});
  }

  cancelBooking(id: number, reason?: string): Observable<Booking> {
    return this.http.put<Booking>(`${this.BASE}/bookings/${id}/cancel`, {}, { params: reason ? { reason } : {} });
  }

  getMyRentals(page = 0, size = 10): Observable<PageResponse<Booking>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<Booking>>(`${this.BASE}/bookings/my-rentals`, { params });
  }

  getMyListings(page = 0, size = 10): Observable<PageResponse<Booking>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<Booking>>(`${this.BASE}/bookings/my-listings`, { params });
  }

  // ── Chat ──────────────────────────────────────────────────
  getChatRooms(): Observable<ChatRoom[]> {
    return this.http.get<ChatRoom[]>(`${this.BASE}/chat/rooms`);
  }

  getMessages(roomId: number, page = 0): Observable<PageResponse<Message>> {
    const params = new HttpParams().set('page', page).set('size', 30);
    return this.http.get<PageResponse<Message>>(`${this.BASE}/chat/rooms/${roomId}/messages`, { params });
  }

  sendMessage(roomId: number, content: string): Observable<Message> {
    return this.http.post<Message>(`${this.BASE}/chat/rooms/${roomId}/messages`, { roomId, content });
  }

  // ── Tracking ──────────────────────────────────────────────
  sendGpsPing(ping: GpsPing): Observable<void> {
    return this.http.post<void>(`${this.BASE}/tracking/ping`, ping);
  }

  getLiveLocation(bookingId: number): Observable<any> {
    return this.http.get<any>(`${this.BASE}/tracking/${bookingId}/live`);
  }

  triggerSos(payload: { bookingId: number; lat: number; lng: number; description?: string }): Observable<SosEvent> {
    return this.http.post<SosEvent>(`${this.BASE}/tracking/sos`, payload);
  }

  // ── Inspections ───────────────────────────────────────────
  submitInspection(bookingId: number, type: 'PRE' | 'POST', formData: FormData): Observable<any> {
    return this.http.post<any>(`${this.BASE}/inspections/${bookingId}/${type}`, formData);
  }

  signInspection(inspectionId: number): Observable<void> {
    return this.http.put<void>(`${this.BASE}/inspections/${inspectionId}/sign`, {});
  }

  getBookingInspections(bookingId: number): Observable<any[]> {
    return this.http.get<any[]>(`${this.BASE}/inspections/booking/${bookingId}`);
  }

  // ── Profile & KYC ─────────────────────────────────────────
  getMe(): Observable<User> {
    return this.http.get<User>(`${this.BASE}/auth/me`);
  }

  uploadKycDocument(type: 'aadhaar' | 'dl', file: File): Observable<any> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<any>(`${this.BASE}/kyc/${type}`, formData);
  }

  getMyKyc(): Observable<KycDocument[]> {
    return this.http.get<KycDocument[]>(`${this.BASE}/kyc/my`);
  }

  getKycFile(docUrl: string): Observable<Blob> {
    let url = docUrl;
    if (docUrl.startsWith('/api/v1/')) {
      url = `${this.BASE}${docUrl.slice('/api/v1'.length)}`;
    } else if (!docUrl.startsWith('/') && !docUrl.startsWith('http')) {
      url = `${this.BASE}/${docUrl}`;
    }
    return this.http.get(url, { responseType: 'blob' });
  }

  // ── Payments & Analytics ──────────────────────────────────
  createPaymentOrder(bookingId: number): Observable<PaymentOrderResponse> {
    return this.http.post<PaymentOrderResponse>(`${this.BASE}/payments/order`, { bookingId });
  }

  verifyPayment(payload: PaymentVerifyRequest): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.BASE}/payments/verify`, payload);
  }

  getOwnerAnalytics(): Observable<OwnerAnalytics> {
    return this.http.get<OwnerAnalytics>(`${this.BASE}/analytics/owner`);
  }

  // ── Reviews & Disputes ────────────────────────────────────
  getVehicleReviews(vehicleId: number, page = 0, size = 5): Observable<PageResponse<ReviewItem>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<ReviewItem>>(`${this.BASE}/reviews/vehicle/${vehicleId}`, { params });
  }

  submitReview(req: ReviewRequest): Observable<any> {
    return this.http.post<any>(`${this.BASE}/reviews`, req);
  }

  raiseDispute(req: DisputeRequest): Observable<void> {
    return this.http.post<void>(`${this.BASE}/disputes`, req);
  }

  getMyDisputes(): Observable<DisputeResponse[]> {
    return this.http.get<DisputeResponse[]>(`${this.BASE}/disputes/my-disputes`);
  }

  getDisputeById(id: number): Observable<DisputeResponse> {
    return this.http.get<DisputeResponse>(`${this.BASE}/disputes/${id}`);
  }

  resolveDispute(id: number, resolution: string): Observable<void> {
    return this.http.put<void>(`${this.BASE}/disputes/${id}/resolve`, { resolution });
  }
}
