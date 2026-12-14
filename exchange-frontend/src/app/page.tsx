import Link from "next/link";
import { BrandMark } from "@/components/brand/BrandMark";

export default function HomePage() {
  return (
    <div className="min-h-screen bg-black text-white">
      {/* Hero Section */}
      <section className="relative min-h-screen flex items-center justify-center overflow-hidden">
        {/* Decorative background */}
        <div className="absolute inset-0">
          {/* Gradient overlays */}
          <div className="absolute inset-0 bg-gradient-to-b from-black via-neutral-950 to-black" />
          <div className="absolute top-0 left-1/4 w-[600px] h-[600px] rounded-full bg-gold-600/5 blur-[120px]" />
          <div className="absolute bottom-0 right-1/4 w-[500px] h-[500px] rounded-full bg-gold-500/5 blur-[100px]" />
          
          {/* Subtle grid pattern */}
          <div 
            className="absolute inset-0 opacity-[0.02]"
            style={{
              backgroundImage: `linear-gradient(rgba(201, 169, 98, 0.3) 1px, transparent 1px),
                               linear-gradient(90deg, rgba(201, 169, 98, 0.3) 1px, transparent 1px)`,
              backgroundSize: '60px 60px'
            }}
          />
          
          {/* Decorative lines */}
          <div className="absolute top-1/4 left-0 w-full h-px bg-gradient-to-r from-transparent via-gold-600/10 to-transparent" />
          <div className="absolute bottom-1/4 left-0 w-full h-px bg-gradient-to-r from-transparent via-gold-600/10 to-transparent" />
        </div>

        {/* Content */}
        <div className="relative z-10 container mx-auto px-4 py-20 text-center">
          {/* Logo - Large with spin and float animation */}
          <div className="flex justify-center mb-8 logo-hover-float">
            <div className="logo-spin-settle">
              <BrandMark className="w-64 h-64 md:w-80 md:h-80 lg:w-96 lg:h-96 drop-shadow-2xl" />
            </div>
          </div>

          {/* Tagline */}
          <div className="flex items-center justify-center gap-4 mb-8 animate-slide-up" style={{ animationDelay: '0.1s' }}>
            <span className="w-12 md:w-20 h-px bg-gradient-to-r from-transparent to-gold-600/60"></span>
            <span className="text-[10px] md:text-xs uppercase tracking-[0.4em] text-gold-600">Simulated Trading Platform</span>
            <span className="w-12 md:w-20 h-px bg-gradient-to-l from-transparent to-gold-600/60"></span>
          </div>

          {/* Main heading */}
          <h1 className="text-4xl md:text-6xl lg:text-7xl font-serif font-light text-white mb-6 animate-slide-up" style={{ animationDelay: '0.2s' }}>
            Trade with
            <span className="block mt-2 text-gradient-gold font-normal">Confidence</span>
          </h1>

          {/* Description */}
          <p className="text-lg md:text-xl text-neutral-400 max-w-2xl mx-auto mb-12 leading-relaxed animate-slide-up" style={{ animationDelay: '0.3s' }}>
            Practice trading fictional stocks and crypto-assets on a unified, fully simulated
            exchange. Synthetic prices, virtual currency, zero real-world risk.
          </p>

          {/* CTA Buttons */}
          <div className="flex flex-col sm:flex-row items-center justify-center gap-4 animate-slide-up" style={{ animationDelay: '0.4s' }}>
            <Link href="/register">
              <button className="px-10 py-4 bg-gradient-to-r from-gold-600 to-gold-500 text-black font-semibold rounded hover:shadow-gold transition-all duration-300 min-w-[200px]">
                Get Started
              </button>
            </Link>
            <Link href="/login">
              <button className="px-10 py-4 border border-neutral-700 text-neutral-300 font-medium rounded hover:border-gold-600/50 hover:text-white hover:bg-gold-600/5 transition-all duration-300 min-w-[200px]">
                Sign In
              </button>
            </Link>
          </div>

          {/* Scroll indicator */}
          <div className="absolute bottom-10 left-1/2 -translate-x-1/2 animate-bounce">
            <svg className="w-6 h-6 text-gold-600/50" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <g strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5}><line x1="12" y1="4" x2="12" y2="19" /><polyline points="6,13 12,19 18,13" /></g>
            </svg>
          </div>
        </div>
      </section>

      {/* Features Section */}
      <section className="relative py-24 bg-gradient-to-b from-black via-neutral-950 to-black">
        <div className="container mx-auto px-4">
          {/* Section Header */}
          <div className="text-center mb-16">
            <div className="flex items-center justify-center gap-4 mb-4">
              <span className="w-8 h-px bg-gold-600/50"></span>
              <span className="text-[10px] uppercase tracking-[0.3em] text-gold-600">Why Choose Us</span>
              <span className="w-8 h-px bg-gold-600/50"></span>
            </div>
            <h2 className="text-3xl md:text-4xl font-serif text-white">
              Built for Excellence
            </h2>
          </div>

          {/* Feature Cards */}
          <div className="grid gap-6 md:grid-cols-3 max-w-5xl mx-auto">
            <FeatureCard
              title="Synthetic Market Data"
              description="A built-in, deterministic market simulator streams prices for fictional stocks and crypto-assets. No real market data, no real money."
              icon={
                <svg className="w-8 h-8" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <g strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5}><polyline points="3,17 9,11 13,14 20,7" /><polyline points="14.5,7 20,7 20,12.5" /></g>
                </svg>
              }
            />
            <FeatureCard
              title="Portfolio Control"
              description="Create multiple portfolios, track your holdings, monitor performance, and analyze your investments."
              icon={
                <svg className="w-8 h-8" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <g strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5}><rect x="4" y="10.5" width="16" height="9" rx="1.5" /><line x1="6" y1="7.5" x2="18" y2="7.5" /><line x1="8" y1="4.5" x2="16" y2="4.5" /></g>
                </svg>
              }
            />
            <FeatureCard
              title="Bank-Grade Security"
              description="JWT authentication, rate limiting, and encrypted sessions protect your assets and data."
              icon={
                <svg className="w-8 h-8" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <g strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5}><polygon points="12,3.5 19,6.3 19,11.5 17.6,16 12,20.5 6.4,16 5,11.5 5,6.3" /><polyline points="9,12 11.2,14.2 15.2,10" /></g>
                </svg>
              }
            />
          </div>
        </div>
      </section>

      {/* Stats Section */}
      <section className="py-20 border-y border-neutral-900">
        <div className="container mx-auto px-4">
          <div className="grid grid-cols-2 md:grid-cols-4 gap-8 md:gap-4">
            <StatItem value="$1M+" label="Demo Balance" />
            <StatItem value="20" label="Fictional Assets" />
            <StatItem value="24/7" label="Simulated Market" />
            <StatItem value="Secure" label="JWT Auth" />
          </div>
        </div>
      </section>

      {/* CTA Section */}
      <section className="py-24 relative overflow-hidden">
        <div className="absolute inset-0 bg-gradient-to-r from-gold-600/5 via-transparent to-gold-600/5" />
        <div className="container mx-auto px-4 relative z-10">
          <div className="max-w-3xl mx-auto text-center">
            <div className="flex justify-center mb-6">
              <BrandMark className="w-24 h-24 opacity-80" />
            </div>
            <h2 className="text-3xl md:text-4xl font-serif text-white mb-4">
              Start Your Journey Today
            </h2>
            <p className="text-neutral-400 mb-8">
              Create an account and practise on a fully simulated exchange with virtual currency.
            </p>
            <Link href="/register">
              <button className="px-12 py-4 bg-gradient-to-r from-gold-600 to-gold-500 text-black font-semibold rounded hover:shadow-gold transition-all duration-300">
                Create Free Account
              </button>
            </Link>
          </div>
        </div>
      </section>

      {/* Footer */}
      <footer className="py-12 border-t border-neutral-900">
        <div className="container mx-auto px-4">
          <div className="flex flex-col md:flex-row items-center justify-between gap-6">
            <div className="flex items-center gap-3">
              <BrandMark className="w-10 h-10" />
              <div>
                <p className="text-sm font-serif text-white">HD INVESTING</p>
                <p className="text-[9px] uppercase tracking-[0.2em] text-gold-600">Corporation</p>
              </div>
            </div>
            <div className="flex items-center gap-8 text-sm text-neutral-500">
              <Link href="/login" className="hover:text-gold-600 transition-colors">Sign In</Link>
              <Link href="/register" className="hover:text-gold-600 transition-colors">Register</Link>
            </div>
            <p className="text-xs text-neutral-600">
              © 2025-2026 Hamed Dawoudzai · MIT License · Simulated platform, virtual currency only
            </p>
          </div>
        </div>
      </footer>
    </div>
  );
}

function FeatureCard({ 
  title, 
  description, 
  icon 
}: { 
  title: string; 
  description: string;
  icon: React.ReactNode;
}) {
  return (
    <div className="group relative p-8 rounded-lg border border-neutral-800/50 bg-neutral-950/50 hover:border-gold-600/30 hover:bg-neutral-900/30 transition-all duration-300 card-hover">
      {/* Corner accent */}
      <div className="absolute top-0 right-0 w-16 h-16 overflow-hidden">
        <div className="absolute top-0 right-0 w-px h-8 bg-gradient-to-b from-gold-600/50 to-transparent" />
        <div className="absolute top-0 right-0 w-8 h-px bg-gradient-to-l from-gold-600/50 to-transparent" />
      </div>
      
      <div className="text-gold-600 mb-4 group-hover:scale-110 transition-transform duration-300">
        {icon}
      </div>
      <h3 className="text-xl font-serif text-white mb-3">{title}</h3>
      <p className="text-sm text-neutral-400 leading-relaxed">{description}</p>
    </div>
  );
}

function StatItem({ value, label }: { value: string; label: string }) {
  return (
    <div className="text-center">
      <p className="text-3xl md:text-4xl font-serif text-white mb-1">{value}</p>
      <p className="text-[10px] uppercase tracking-[0.2em] text-neutral-500">{label}</p>
    </div>
  );
}
