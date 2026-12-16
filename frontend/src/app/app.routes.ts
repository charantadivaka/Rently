import { Routes } from '@angular/router';
import { authGuard, guestGuard, ownerGuard, adminGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  // Public routes
  {
    path: '',
    loadComponent: () => import('./modules/home/home.component').then(m => m.HomeComponent)
  },
  {
    path: 'auth',
    canActivate: [guestGuard],
    children: [
      {
        path: 'login',
        loadComponent: () => import('./modules/auth/login/login.component').then(m => m.LoginComponent)
      },
      {
        path: 'register',
        loadComponent: () => import('./modules/auth/register/register.component').then(m => m.RegisterComponent)
      }
    ]
  },

  // Vehicle browsing (public)
  {
    path: 'vehicles',
    loadComponent: () => import('./modules/renter/search/search.component').then(m => m.SearchComponent)
  },
  {
    path: 'vehicles/:id',
    loadComponent: () => import('./modules/renter/vehicle-detail/vehicle-detail.component').then(m => m.VehicleDetailComponent)
  },

  // Protected routes
  {
    path: 'dashboard',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/dashboard/dashboard.component').then(m => m.DashboardComponent)
  },
  {
    path: 'kyc',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/kyc/kyc.component').then(m => m.KycComponent)
  },
  {
    path: 'disputes',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/disputes/my-disputes.component').then(m => m.MyDisputesComponent)
  },
  {
    path: 'disputes/raise/:bookingId',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/disputes/raise-dispute.component').then(m => m.RaiseDisputeComponent)
  },
  {
    path: 'disputes/:id',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/disputes/dispute-detail.component').then(m => m.DisputeDetailComponent)
  },
  {
    path: 'reviews/leave/:bookingId',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/reviews/leave-review.component').then(m => m.LeaveReviewComponent)
  },
  {
    path: 'profile',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/profile/profile.component').then(m => m.ProfileComponent)
  },
  {
    path: 'bookings',
    canActivate: [authGuard],
    children: [
      {
        path: '',
        loadComponent: () => import('./modules/renter/my-rentals/my-rentals.component').then(m => m.MyRentalsComponent)
      },
      {
        path: ':id/inspect/:type',
        loadComponent: () => import('./modules/inspection/inspection.component').then(m => m.InspectionComponent)
      },
      {
        path: ':id/ride',
        loadComponent: () => import('./modules/renter/active-ride/active-ride.component').then(m => m.ActiveRideComponent)
      }
    ]
  },
  {
    path: 'chat',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/chat/chat.component').then(m => m.ChatComponent)
  },
  {
    path: 'chat/:roomId',
    canActivate: [authGuard],
    loadComponent: () => import('./modules/chat/chat-room/chat-room.component').then(m => m.ChatRoomComponent)
  },

  // Owner routes
  {
    path: 'owner',
    canActivate: [authGuard, ownerGuard],
    children: [
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'dashboard'
      },
      {
        path: 'dashboard',
        loadComponent: () => import('./modules/owner/owner-dashboard/owner-dashboard.component').then(m => m.OwnerDashboardComponent)
      },
      {
        path: 'list-vehicle',
        loadComponent: () => import('./modules/owner/list-vehicle/list-vehicle.component').then(m => m.ListVehicleComponent)
      },
      {
        path: 'bookings',
        loadComponent: () => import('./modules/owner/manage-bookings/manage-bookings.component').then(m => m.ManageBookingsComponent)
      }
    ]
  },

  // Admin routes
  {
    path: 'admin',
    canActivate: [authGuard, adminGuard],
    children: [
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'dashboard'
      },
      {
        path: 'dashboard',
        loadComponent: () => import('./modules/admin/admin-dashboard/admin-dashboard.component').then(m => m.AdminDashboardComponent)
      }
    ]
  },

  // Fallback
  { 
    path: '**', 
    loadComponent: () => import('./modules/not-found/not-found.component').then(m => m.NotFoundComponent)
  }
];
