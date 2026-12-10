import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CommonModule } from '@angular/common';

@Component({
  selector: 'app-home',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="home-page">

      <!-- ── Hero Section ─────────────────────────────────── -->
      <section class="hero">
        <div class="hero-bg">
          <div class="hero-orb orb-1"></div>
          <div class="hero-orb orb-2"></div>
          <div class="hero-orb orb-3"></div>
          <div class="hero-grid"></div>
        </div>
        <div class="container hero-content animate-fade-up">
          <div class="hero-badge">🚀 Peer-to-Peer Vehicle Rental</div>
          <h1 class="hero-title">
            Rent vehicles from<br/>
            <span class="gradient-text">people around you</span>
          </h1>
          <p class="hero-subtitle">
            Affordable bikes, scooters & cars from verified owners near you.
            Earn passive income or explore your city — all on one platform.
          </p>
          <div class="hero-actions">
            <a routerLink="/vehicles" class="btn btn-primary btn-lg">
              🔍 Explore Vehicles
            </a>
            <a routerLink="/auth/register" class="btn btn-ghost btn-lg">
              💰 List Your Vehicle →
            </a>
          </div>

          <!-- Stats Strip -->
          <div class="hero-stats">
            <div class="hero-stat" *ngFor="let s of stats">
              <span class="stat-num">{{ s.num }}</span>
              <span class="stat-desc">{{ s.desc }}</span>
            </div>
          </div>
        </div>

        <!-- Floating Vehicle Cards -->
        <div class="floating-cards">
          <div class="float-card card-glass" *ngFor="let card of floatingCards; let i = index"
               [style.animation-delay]="i * 0.4 + 's'">
            <span class="float-icon">{{ card.icon }}</span>
            <div>
              <strong>{{ card.title }}</strong>
              <small>{{ card.subtitle }}</small>
            </div>
          </div>
        </div>
      </section>

      <!-- ── How It Works ────────────────────────────────── -->
      <section class="section how-it-works">
        <div class="container">
          <div class="section-header">
            <div class="section-tag">Simple Process</div>
            <h2>How Rently Works</h2>
            <p>Get on the road in three easy steps</p>
          </div>
          <div class="steps-grid">
            <div class="step-card card" *ngFor="let step of steps">
              <div class="step-number">{{ step.num }}</div>
              <div class="step-icon">{{ step.icon }}</div>
              <h3>{{ step.title }}</h3>
              <p>{{ step.desc }}</p>
            </div>
          </div>
        </div>
      </section>

      <!-- ── Vehicle Types ───────────────────────────────── -->
      <section class="section vehicle-types">
        <div class="container">
          <div class="section-header">
            <div class="section-tag">Fleet</div>
            <h2>Every Vehicle Type</h2>
            <p>From quick errands to weekend adventures</p>
          </div>
          <div class="types-grid">
            <a [routerLink]="['/vehicles']" [queryParams]="{type: vt.type}" class="type-card card"
               *ngFor="let vt of vehicleTypes">
              <div class="type-icon">{{ vt.icon }}</div>
              <h4>{{ vt.name }}</h4>
              <p class="type-price">From ₹{{ vt.from }}/hr</p>
            </a>
          </div>
        </div>
      </section>

      <!-- ── Features ────────────────────────────────────── -->
      <section class="section features">
        <div class="container">
          <div class="section-header">
            <div class="section-tag">Why Rently</div>
            <h2>Built for Trust & Safety</h2>
          </div>
          <div class="features-grid">
            <div class="feature-card card" *ngFor="let f of features">
              <div class="feature-icon">{{ f.icon }}</div>
              <h3>{{ f.title }}</h3>
              <p>{{ f.desc }}</p>
            </div>
          </div>
        </div>
      </section>

      <!-- ── Testimonials ────────────────────────────────── -->
      <section class="section testimonials">
        <div class="container">
          <div class="section-header">
            <div class="section-tag">Community</div>
            <h2>What Users Say</h2>
          </div>
          <div class="testimonials-grid">
            <div class="testimonial-card card-glass" *ngFor="let t of testimonials">
              <div class="stars">
                <span class="star filled" *ngFor="let s of [1,2,3,4,5]">★</span>
              </div>
              <p>"{{ t.text }}"</p>
              <div class="testimonial-author">
                <div class="author-avatar">{{ t.name[0] }}</div>
                <div>
                  <strong>{{ t.name }}</strong>
                  <small>{{ t.role }}</small>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- ── CTA Banner ───────────────────────────────────── -->
      <section class="cta-section">
        <div class="container cta-content">
          <h2>Ready to ride or earn?</h2>
          <p>Join thousands of users already on Rently</p>
          <div class="cta-actions">
            <a routerLink="/auth/register" class="btn btn-primary btn-lg">
              Get Started Free 🚀
            </a>
            <a routerLink="/vehicles" class="btn btn-ghost btn-lg">
              Browse Vehicles
            </a>
          </div>
        </div>
      </section>

      <!-- ── Footer ─────────────────────────────────────── -->
      <footer class="footer">
        <div class="container footer-content">
          <div class="footer-brand">
            <span>🏍️</span>
            <span class="brand-gradient">Rently</span>
            <p>P2P Vehicle Rental Platform</p>
          </div>
          <div class="footer-links">
            <a routerLink="/vehicles">Explore</a>
            <a routerLink="/auth/register">Register</a>
            <a routerLink="/auth/login">Login</a>
          </div>
          <p class="footer-copy">© {{ currentYear }} Rently. All rights reserved.</p>
        </div>
      </footer>
    </div>
  `,
  styles: [`
    .home-page { overflow-x: hidden; }

    /* ── Hero ──────────────────────────────────────────── */
    .hero {
      position: relative; min-height: 100vh;
      display: flex; align-items: center;
      overflow: hidden; padding: 80px 0 60px;
    }
    .hero-bg { position: absolute; inset: 0; z-index: 0; }
    .hero-orb {
      position: absolute; border-radius: 50%;
      filter: blur(100px); opacity: 0.12;
    }
    .orb-1 { width: 700px; height: 700px; background: var(--primary); top: -200px; left: -200px; }
    .orb-2 { width: 500px; height: 500px; background: var(--accent); bottom: -100px; right: -100px; }
    .orb-3 { width: 300px; height: 300px; background: var(--accent-orange); top: 40%; left: 50%; }

    .hero-grid {
      position: absolute; inset: 0;
      background-image:
        linear-gradient(var(--glass-border) 1px, transparent 1px),
        linear-gradient(90deg, var(--glass-border) 1px, transparent 1px);
      background-size: 60px 60px;
      mask-image: radial-gradient(ellipse at center, black 40%, transparent 80%);
    }

    .hero-content {
      position: relative; z-index: 1;
      text-align: center;
      max-width: 800px; margin: 0 auto;
    }

    .hero-badge {
      display: inline-flex; align-items: center; gap: 8px;
      background: rgba(108,99,255,0.15);
      border: 1px solid rgba(108,99,255,0.3);
      color: var(--primary-light);
      padding: 6px 18px; border-radius: var(--radius-full);
      font-size: 0.85rem; font-weight: 600; margin-bottom: 28px;
    }

    .hero-title {
      font-size: clamp(2.5rem, 6vw, 4.5rem);
      font-weight: 800; line-height: 1.1;
      margin-bottom: 24px;
    }
    .gradient-text {
      background: linear-gradient(135deg, var(--primary-light), var(--accent));
      -webkit-background-clip: text; -webkit-text-fill-color: transparent;
    }

    .hero-subtitle {
      font-size: clamp(1rem, 2vw, 1.2rem);
      color: var(--text-secondary);
      max-width: 600px; margin: 0 auto 40px;
      line-height: 1.7;
    }

    .hero-actions {
      display: flex; gap: 16px; justify-content: center;
      flex-wrap: wrap; margin-bottom: 60px;
    }

    .hero-stats {
      display: flex; gap: 48px; justify-content: center;
      flex-wrap: wrap;
      border-top: 1px solid var(--glass-border);
      padding-top: 40px;
    }
    .hero-stat { text-align: center; }
    .stat-num {
      display: block; font-size: 2rem; font-weight: 800;
      background: linear-gradient(135deg, var(--primary-light), var(--accent));
      -webkit-background-clip: text; -webkit-text-fill-color: transparent;
    }
    .stat-desc { font-size: 0.85rem; color: var(--text-secondary); }

    .floating-cards {
      position: absolute; right: 5%; top: 50%; transform: translateY(-50%);
      display: flex; flex-direction: column; gap: 16px;
    }
    .float-card {
      display: flex; align-items: center; gap: 12px;
      padding: 14px 20px; border-radius: var(--radius-md);
      animation: floatCard 3s ease-in-out infinite alternate;
      min-width: 220px;
    }
    @keyframes floatCard {
      from { transform: translateY(0); }
      to   { transform: translateY(-10px); }
    }
    .float-icon { font-size: 1.6rem; }
    .float-card strong { display: block; font-size: 0.9rem; }
    .float-card small { color: var(--text-secondary); font-size: 0.75rem; }

    @media (max-width: 900px) {
      .floating-cards { display: none; }
      .hero { padding: 120px 0 60px; }
    }

    /* ── Sections ─────────────────────────────────────── */
    .section { padding: 100px 0; }
    .section-header { text-align: center; margin-bottom: 60px; }
    .section-tag {
      display: inline-block;
      background: rgba(108,99,255,0.15);
      border: 1px solid rgba(108,99,255,0.3);
      color: var(--primary-light);
      padding: 4px 16px; border-radius: var(--radius-full);
      font-size: 0.8rem; font-weight: 600; margin-bottom: 16px;
    }
    .section-header h2 { margin-bottom: 12px; }
    .section-header p { color: var(--text-secondary); }

    /* ── How It Works ─────────────────────────────────── */
    .how-it-works { background: var(--bg-surface); }
    .steps-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(250px, 1fr));
      gap: 24px;
    }
    .step-card { text-align: center; padding: 40px 28px; position: relative; }
    .step-number {
      position: absolute; top: -16px; left: 50%; transform: translateX(-50%);
      width: 36px; height: 36px; border-radius: 50%;
      background: linear-gradient(135deg, var(--primary), var(--primary-dark));
      color: #fff; font-weight: 700; font-size: 0.9rem;
      display: flex; align-items: center; justify-content: center;
      box-shadow: 0 0 20px rgba(108,99,255,0.4);
    }
    .step-icon { font-size: 3rem; margin-bottom: 16px; }
    .step-card h3 { font-size: 1.1rem; margin-bottom: 10px; }
    .step-card p { font-size: 0.875rem; color: var(--text-secondary); line-height: 1.6; }

    /* ── Vehicle Types ────────────────────────────────── */
    .types-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
      gap: 16px;
    }
    .type-card {
      text-align: center; padding: 32px 20px;
      cursor: pointer; text-decoration: none; color: var(--text-primary);
      transition: all var(--transition);
    }
    .type-card:hover { border-color: var(--primary); box-shadow: var(--shadow-glow); }
    .type-icon { font-size: 2.5rem; margin-bottom: 12px; }
    .type-card h4 { font-size: 0.95rem; margin-bottom: 6px; }
    .type-price { font-size: 0.8rem; color: var(--primary-light); font-weight: 600; }

    /* ── Features ─────────────────────────────────────── */
    .features { background: var(--bg-surface); }
    .features-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
      gap: 24px;
    }
    .feature-card { padding: 36px 28px; }
    .feature-icon { font-size: 2.5rem; margin-bottom: 16px; }
    .feature-card h3 { font-size: 1.05rem; margin-bottom: 10px; }
    .feature-card p { font-size: 0.875rem; color: var(--text-secondary); line-height: 1.6; }

    /* ── Testimonials ─────────────────────────────────── */
    .testimonials-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
      gap: 24px;
    }
    .testimonial-card { padding: 32px; }
    .testimonial-card .stars { margin-bottom: 16px; }
    .star.filled { color: #F7B731; font-size: 1rem; }
    .testimonial-card p {
      font-size: 0.95rem; line-height: 1.7; color: var(--text-secondary);
      margin-bottom: 20px; font-style: italic;
    }
    .testimonial-author { display: flex; align-items: center; gap: 12px; }
    .author-avatar {
      width: 40px; height: 40px; border-radius: 50%;
      background: linear-gradient(135deg, var(--primary), var(--accent));
      display: flex; align-items: center; justify-content: center;
      font-weight: 700; color: #fff;
    }
    .testimonial-author strong { display: block; font-size: 0.9rem; }
    .testimonial-author small { font-size: 0.75rem; color: var(--text-muted); }

    /* ── CTA ──────────────────────────────────────────── */
    .cta-section {
      padding: 100px 0;
      background: linear-gradient(135deg, rgba(108,99,255,0.1), rgba(255,107,107,0.05));
      border-top: 1px solid var(--glass-border);
      border-bottom: 1px solid var(--glass-border);
      text-align: center;
    }
    .cta-content h2 { font-size: clamp(1.8rem, 4vw, 2.8rem); margin-bottom: 12px; }
    .cta-content p { color: var(--text-secondary); margin-bottom: 36px; }
    .cta-actions { display: flex; gap: 16px; justify-content: center; flex-wrap: wrap; }

    /* ── Footer ───────────────────────────────────────── */
    .footer { padding: 48px 0; background: var(--bg-surface); }
    .footer-content { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 24px; }
    .footer-brand { display: flex; align-items: center; gap: 10px; }
    .footer-brand span:first-child { font-size: 1.4rem; }
    .brand-gradient {
      font-family: var(--font-heading); font-size: 1.3rem; font-weight: 700;
      background: linear-gradient(135deg, var(--primary-light), var(--accent));
      -webkit-background-clip: text; -webkit-text-fill-color: transparent;
    }
    .footer-brand p { display: none; }
    .footer-links { display: flex; gap: 24px; }
    .footer-links a { color: var(--text-secondary); font-size: 0.875rem; transition: color var(--transition); }
    .footer-links a:hover { color: var(--primary-light); }
    .footer-copy { color: var(--text-muted); font-size: 0.8rem; }
  `]
})
export class HomeComponent {
  readonly currentYear = new Date().getFullYear();

  stats = [
    { num: '5,000+', desc: 'Active Vehicles' },
    { num: '12,000+', desc: 'Happy Renters' },
    { num: '₹50L+', desc: 'Earned by Owners' },
    { num: '4.8★', desc: 'Avg Rating' }
  ];

  floatingCards = [
    { icon: '🏍️', title: 'Royal Enfield Classic', subtitle: '₹120/hr · 4.9★' },
    { icon: '🚗', title: 'Hyundai i20', subtitle: '₹250/hr · 4.7★' },
    { icon: '🛵', title: 'Honda Activa', subtitle: '₹60/hr · 4.8★' }
  ];

  steps = [
    { num: '01', icon: '🔍', title: 'Search & Filter', desc: 'Browse hundreds of verified vehicles near you filtered by type, price, and availability.' },
    { num: '02', icon: '📋', title: 'Book Instantly', desc: 'Select your time slot, pay securely online, and connect with the owner via masked chat.' },
    { num: '03', icon: '🚀', title: 'Ride & Return', desc: 'Pick up the vehicle, enjoy your ride with live GPS tracking, and return safely.' }
  ];

  vehicleTypes = [
    { icon: '🏍️', name: 'Bikes', from: 80, type: 'BIKE' },
    { icon: '🛵', name: 'Scooters', from: 50, type: 'SCOOTER' },
    { icon: '🚗', name: 'Cars', from: 200, type: 'CAR' },
    { icon: '🚙', name: 'SUVs', from: 350, type: 'SUV' },
    { icon: '⚡', name: 'EVs', from: 120, type: 'EV' }
  ];

  features = [
    { icon: '🔒', title: 'Masked Communication', desc: 'Your personal phone number is never shared. All chats are private to each booking.' },
    { icon: '📍', title: 'Live GPS Tracking', desc: 'Real-time location sharing keeps owners informed and renters safe during every trip.' },
    { icon: '🆘', title: 'SOS Emergency Alert', desc: 'One-tap SOS notifies your emergency contact and the vehicle owner instantly.' },
    { icon: '🛡️', title: 'KYC Verified Users', desc: 'All users go through Aadhaar and driving license verification for maximum trust.' },
    { icon: '📸', title: 'Pre & Post Inspection', desc: 'Photo-based vehicle inspections before and after every ride protect both parties.' },
    { icon: '⭐', title: 'Review System', desc: 'Transparent ratings for owners, renters, and vehicles with content moderation.' }
  ];

  testimonials = [
    { text: 'Found a Royal Enfield just 2 km away. The inspection feature was super reassuring. Highly recommend!', name: 'Arjun Singh', role: 'Frequent Renter' },
    { text: 'I earn ₹15,000/month renting out my car during weekdays. The payout is prompt and the process is seamless.', name: 'Priya Sharma', role: 'Vehicle Owner' },
    { text: 'The SOS button gave me immense confidence during a solo trip. Brilliant safety feature.', name: 'Kavya Nair', role: 'Traveler' }
  ];
}
