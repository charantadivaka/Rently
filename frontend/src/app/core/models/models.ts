// Core Interfaces matching backend DTOs

export interface User {
  id: number;
  name: string;
  email: string;
  phone?: string;
  role: 'OWNER' | 'RENTER' | 'BOTH' | 'ADMIN';
  profilePicUrl?: string;
  aadhaarVerified: boolean;
  dlVerified: boolean;
  walletBalance?: number;
  avgRating?: number;
  totalReviews?: number;
  emergencyContactName?: string;
  emergencyContactPhone?: string;
}

export interface KycDocument {
  id: number;
  userId: number;
  userName: string;
  userEmail: string;
  docType: 'AADHAAR' | 'DRIVING_LICENSE' | string;
  docUrl: string;
  status: 'PENDING' | 'VERIFIED' | 'REJECTED' | string;
  rejectionReason?: string;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}

export interface Vehicle {
  id: number;
  owner: User;
  vehicleType: VehicleType;
  brand: string;
  model: string;
  year: number;
  color: string;
  basePricePerHour: number;
  securityDeposit: number;
  locationAddress: string;
  locationLat: number;
  locationLng: number;
  fuelType: string;
  transmission: string;
  seatingCapacity: number;
  description: string;
  available: boolean;
  avgRating: number;
  totalTrips: number;
  mediaList: VehicleMedia[];
  insuranceValidUntil?: string;
}

export interface VehicleMedia {
  id: number;
  url: string;
  mediaType: 'IMAGE' | 'VIDEO';
  angleTag?: string;
  primary: boolean;
}

export interface VehicleAvailabilityBlock {
  id: number;
  vehicleId: number;
  availableFrom: string;
  availableTo: string;
  blocked: boolean;
  blockReason?: string;
}

export interface ReviewItem {
  id: number;
  bookingId: number;
  reviewerId: number;
  reviewerName: string;
  rating: number;
  comment?: string;
  reviewType: string;
  createdAt: string;
}

export type VehicleType = 'BIKE' | 'SCOOTER' | 'CAR' | 'SUV' | 'EV';

export interface Booking {
  id: number;
  bookingCode: string;
  status: BookingStatus;
  startTime: string;
  endTime: string;
  totalHours: number;
  baseAmount: number;
  platformFee: number;
  securityDeposit: number;
  totalAmount: number;
  ownerPayout?: number;
  pickupLocation?: string;
  dropoffLocation?: string;
  surgePriceApplied?: boolean;
  hasReviewed?: boolean;
  hasReviewedVehicle?: boolean;
  hasReviewedUser?: boolean;
  vehicle: VehicleSummary;
  owner: UserSummary;
  renter: UserSummary;
  createdAt?: string;
}

export type BookingStatus =
  'PENDING' | 'CONFIRMED' | 'ACTIVE' | 'COMPLETED' | 'CANCELLED' | 'DISPUTED' | 'IN_REVIEW';

export interface VehicleSummary {
  id: number;
  brand: string;
  model: string;
  vehicleType: string;
  primaryImageUrl?: string;
}

export interface UserSummary {
  id: number;
  name: string;
  profilePicUrl?: string;
  avgRating: number;
}

export interface ChatRoom {
  id: number;
  booking: { id: number; bookingCode: string };
  owner: UserSummary;
  renter: UserSummary;
  active: boolean;
}

export interface Message {
  id: number;
  roomId: number;
  senderId: number;
  senderName: string;
  content: string;
  read: boolean;
  sentAt: string;
}

export interface GpsPing {
  bookingId: number;
  lat: number;
  lng: number;
  speedKmph?: number;
}

export interface SosEvent {
  id: number;
  bookingId: number;
  lat: number;
  lng: number;
  status: 'ACTIVE' | 'RESOLVED';
  triggeredBy: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
}

// ── Reviews & Disputes ──────────────────────────────────────

export interface ReviewRequest {
  bookingId: number;
  rating: number;
  comment?: string;
  reviewType: 'OWNER_TO_RENTER' | 'RENTER_TO_OWNER' | 'RENTER_TO_VEHICLE';
}

export interface DisputeRequest {
  bookingId: number;
  reason: string;
  description: string;
}

export interface DisputeResponse {
  id: number;
  status: 'PENDING' | 'RESOLVED' | 'REJECTED';
  reason: string;
  description: string;
  adminResolution?: string;
  resolvedAt?: string;
  createdAt: string;
  resolvedBy?: { id: number; name: string; email: string };
  raisedBy: { id: number; name: string; email: string };
  booking: {
    id: number;
    bookingCode: string;
    vehicle: { id: number; brand: string; model: string };
    owner: { id: number; name: string; email: string };
    renter: { id: number; name: string; email: string };
  };
}

// ── Payments & Analytics ──────────────────────────────────

export interface PaymentOrderResponse {
  orderId: string;
  amount: number;
  currency: string;
  keyId: string;
}

export interface PaymentVerifyRequest {
  razorpayOrderId: string;
  razorpayPaymentId: string;
  razorpaySignature: string;
}

export interface OwnerAnalytics {
  totalVehicles: number;
  totalBookings: number;
  totalRevenue: number;
  averageRating: number;
  revenueByMonth: Record<string, number>;
}
