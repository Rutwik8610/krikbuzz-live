import {
  ArrowRight,
  Award,
  Bot,
  ChevronRight,
  Compass,
  MessageSquare,
  Radio,
  Sparkles,
  Target,
  Trophy,
  Zap,
} from 'lucide-react';
import type { AuthUser } from '../types/auth';
import type { NavSection } from './Navbar';

interface HomePageProps {
  user: AuthUser | null;
  onNavigate: (section: NavSection) => void;
}

const FEATURES: {
  title: string;
  description: string;
  icon: typeof Radio;
  accent: string;
  target: NavSection;
  ctaLabel: string;
}[] = [
  {
    title: 'Live Match Centre',
    description:
      'Follow real-time scores, complete batting and bowling scorecards, and ball-by-ball updates over WebSockets.',
    icon: Radio,
    accent: 'text-emerald-400 bg-emerald-500/15 ring-emerald-500/30',
    target: 'matches',
    ctaLabel: 'Open Matches',
  },
  {
    title: 'AI Match Assistant',
    description:
      'Ask the Match natural-language questions and get answers grounded strictly in verified ball-by-ball records.',
    icon: Bot,
    accent: 'text-sky-400 bg-sky-500/15 ring-sky-500/30',
    target: 'matches',
    ctaLabel: 'Try Ask AI',
  },
  {
    title: 'AI Live Commentary',
    description:
      'Instant ball-by-ball commentary and 3-highlight AI innings summaries generated automatically without blocking play.',
    icon: Sparkles,
    accent: 'text-amber-400 bg-amber-500/15 ring-amber-500/30',
    target: 'matches',
    ctaLabel: 'Read Commentary',
  },
  {
    title: 'Fan Predictions',
    description:
      'Predict next-ball outcomes, next-over run buckets, innings totals, and match winners with automated settlement.',
    icon: Target,
    accent: 'text-violet-400 bg-violet-500/15 ring-violet-500/30',
    target: 'matches',
    ctaLabel: 'Make Predictions',
  },
  {
    title: 'Global Leaderboard',
    description:
      'Earn points for accurate calls, track your prediction accuracy, and compete across global and match rankings.',
    icon: Trophy,
    accent: 'text-emerald-400 bg-emerald-500/15 ring-emerald-500/30',
    target: 'leaderboard',
    ctaLabel: 'View Leaderboard',
  },
  {
    title: 'Fan Community',
    description:
      'Join real-time match chat rooms with fellow cricket fans, protected by rate limiting and live moderation.',
    icon: MessageSquare,
    accent: 'text-rose-400 bg-rose-500/15 ring-rose-500/30',
    target: 'matches',
    ctaLabel: 'Join Match Chat',
  },
];

const STEPS = [
  {
    step: '01',
    title: 'Follow Live Matches',
    description:
      'Jump into the Matches hub to track live, upcoming, and completed fixtures with instant WebSocket scorecards.',
    icon: Zap,
  },
  {
    step: '02',
    title: 'Interact with AI',
    description:
      'Read live AI ball commentary, inspect 3-highlight innings summaries, and ask the AI Match Assistant anything.',
    icon: Bot,
  },
  {
    step: '03',
    title: 'Predict & Climb',
    description:
      'Submit next-ball, next-over, and match predictions before lock-in to earn points on the Global Leaderboard.',
    icon: Award,
  },
];

export function HomePage({ user, onNavigate }: HomePageProps) {
  const scrollToFeatures = () => {
    document.getElementById('home-features')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  return (
    <div className="space-y-20 pb-8">
      {/* Hero Section */}
      <section className="relative overflow-hidden rounded-3xl border border-slate-800/80 bg-gradient-to-br from-slate-900 via-slate-950 to-slate-900 px-6 py-14 shadow-2xl sm:px-10 sm:py-20 lg:px-14">
        {/* Subtle sports-tech stadium glow & pitch lines */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -top-24 right-0 h-80 w-80 rounded-full bg-emerald-500/15 blur-3xl"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -bottom-24 left-0 h-72 w-72 rounded-full bg-sky-500/10 blur-3xl"
        />
        {/* Tactical Cricket Ground & Fielders Illustration */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute top-1/2 right-8 hidden h-80 w-80 -translate-y-1/2 rounded-full border-2 border-emerald-500/25 bg-[radial-gradient(circle_at_center,rgba(16,185,129,0.12)_0%,rgba(15,23,42,0.4)_70%,transparent_100%)] shadow-[0_0_50px_rgba(16,185,129,0.12)] lg:block xl:right-12 xl:h-96 xl:w-96"
        >
          {/* 30-yard fielding circle */}
          <div className="absolute inset-9 rounded-full border border-dashed border-sky-400/30" />

          {/* Subtle turf mow rings */}
          <div className="absolute inset-4 rounded-full border border-emerald-500/10" />

          {/* Central Pitch Strip */}
          <div className="absolute top-1/2 left-1/2 h-28 w-10 -translate-x-1/2 -translate-y-1/2 rounded-sm border border-amber-300/25 bg-amber-500/10">
            {/* Popping creases */}
            <div className="absolute inset-x-1 top-3 h-px bg-white/30" />
            <div className="absolute inset-x-1 bottom-3 h-px bg-white/30" />
            {/* Stumps */}
            <div className="absolute top-1.5 left-1/2 h-1 w-2.5 -translate-x-1/2 rounded-full bg-amber-300/70" />
            <div className="absolute bottom-1.5 left-1/2 h-1 w-2.5 -translate-x-1/2 rounded-full bg-amber-300/70" />
          </div>

          {/* Shot trajectory arc */}
          <svg
            viewBox="0 0 200 200"
            className="absolute inset-0 h-full w-full opacity-55"
            fill="none"
          >
            <path
              d="M 100 84 Q 134 56 174 44"
              stroke="url(#shotGrad)"
              strokeWidth="1.5"
              strokeDasharray="3 3"
            />
            <defs>
              <linearGradient id="shotGrad" x1="100" y1="84" x2="174" y2="44" gradientUnits="userSpaceOnUse">
                <stop stopColor="#34d399" />
                <stop offset="1" stopColor="#38bdf8" stopOpacity="0.2" />
              </linearGradient>
            </defs>
          </svg>

          {/* Two Batters (emerald) */}
          <span
            title="Striker"
            className="absolute top-[38%] left-1/2 h-2.5 w-2.5 -translate-x-1/2 rounded-full bg-emerald-400 ring-4 ring-emerald-400/25"
          />
          <span
            title="Non-Striker"
            className="absolute bottom-[37%] left-[44%] h-2.5 w-2.5 rounded-full bg-emerald-300/90 ring-2 ring-emerald-400/20"
          />

          {/* Bowler (amber pulse) */}
          <span
            title="Bowler"
            className="absolute bottom-[27%] left-1/2 h-2.5 w-2.5 -translate-x-1/2 rounded-full bg-amber-400 ring-4 ring-amber-400/25"
          />

          {/* Fielders (sky-blue nodes inside & outside 30-yard circle) */}
          {[
            { top: '26%', left: '50%' }, // Wicketkeeper
            { top: '25%', left: '60%' }, // Slip
            { top: '38%', left: '72%' }, // Point
            { top: '53%', left: '74%' }, // Cover
            { top: '67%', left: '64%' }, // Mid-off
            { top: '68%', left: '36%' }, // Mid-on
            { top: '52%', left: '25%' }, // Mid-wicket
            { top: '37%', left: '27%' }, // Square leg
            { top: '14%', left: '32%' }, // Deep fine leg
            { top: '16%', left: '74%' }, // Third man / deep point
          ].map((pos, idx) => (
            <span
              key={idx}
              style={{ top: pos.top, left: pos.left }}
              className="absolute h-2.5 w-2.5 -translate-x-1/2 -translate-y-1/2 rounded-full bg-sky-400 shadow-[0_0_10px_rgba(56,189,248,0.8)] ring-2 ring-sky-300/30"
            />
          ))}
        </div>

        <div className="relative max-w-3xl">
          <span className="inline-flex items-center gap-2 rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3.5 py-1 text-xs font-semibold tracking-wide text-emerald-300">
            <Radio className="h-3.5 w-3.5" />
            Real-Time Cricket Intelligence
          </span>

          <h1 className="mt-6 text-4xl font-extrabold tracking-tight text-white sm:text-5xl lg:text-6xl">
            Every Ball.{' '}
            <span className="bg-gradient-to-r from-emerald-400 to-sky-400 bg-clip-text text-transparent">
              Every Moment.
            </span>{' '}
            Every Insight.
          </h1>

          <p className="mt-5 max-w-2xl text-base leading-relaxed text-slate-300 sm:text-lg">
            Krikbuzz Live brings together real-time ball-by-ball scorecards, AI-powered commentary
            and match Q&amp;A, live fan predictions, and community chat in one fast, unified cricket
            match centre.
          </p>

          <div className="mt-8 flex flex-wrap items-center gap-4">
            <button
              type="button"
              onClick={() => onNavigate('matches')}
              className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-6 py-3.5 text-sm font-bold text-slate-950 shadow-lg shadow-emerald-500/20 transition hover:bg-emerald-400"
            >
              Explore Matches
              <ArrowRight className="h-4 w-4" />
            </button>
            <button
              type="button"
              onClick={scrollToFeatures}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900/80 px-6 py-3.5 text-sm font-semibold text-slate-200 transition hover:border-slate-600 hover:bg-slate-800 hover:text-white"
            >
              <Compass className="h-4 w-4 text-sky-400" />
              Discover Features
            </button>
          </div>
        </div>
      </section>

      {/* Features Section */}
      <section id="home-features" aria-labelledby="features-heading" className="space-y-8">
        <div className="max-w-2xl">
          <p className="text-xs font-bold uppercase tracking-widest text-emerald-400">
            Platform Capabilities
          </p>
          <h2 id="features-heading" className="mt-2 text-2xl font-bold text-white sm:text-3xl">
            Built for Modern Cricket Fans
          </h2>
          <p className="mt-2 text-sm text-slate-400 sm:text-base">
            Everything you need to follow live action, analyze momentum, and compete with fans
            worldwide.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map((feature) => {
            const Icon = feature.icon;
            return (
              <div
                key={feature.title}
                className="group flex flex-col justify-between rounded-2xl border border-slate-800/90 bg-slate-900/60 p-6 transition hover:-translate-y-0.5 hover:border-emerald-500/40 hover:bg-slate-900"
              >
                <div>
                  <span
                    className={`inline-flex h-11 w-11 items-center justify-center rounded-xl ring-1 ${feature.accent}`}
                  >
                    <Icon className="h-5 w-5" />
                  </span>
                  <h3 className="mt-4 text-lg font-bold text-white">{feature.title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-slate-400">
                    {feature.description}
                  </p>
                </div>

                <button
                  type="button"
                  onClick={() => onNavigate(feature.target)}
                  className="mt-5 inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-400 transition group-hover:text-emerald-300"
                >
                  {feature.ctaLabel}
                  <ChevronRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
                </button>
              </div>
            );
          })}
        </div>
      </section>

      {/* How It Works */}
      <section
        aria-labelledby="how-it-works-heading"
        className="rounded-3xl border border-slate-800/80 bg-slate-900/40 p-6 sm:p-10"
      >
        <div className="max-w-2xl">
          <p className="text-xs font-bold uppercase tracking-widest text-sky-400">How It Works</p>
          <h2 id="how-it-works-heading" className="mt-2 text-2xl font-bold text-white sm:text-3xl">
            From First Ball to Final Leaderboard
          </h2>
        </div>

        <div className="mt-8 grid grid-cols-1 gap-6 md:grid-cols-3">
          {STEPS.map((item) => {
            const Icon = item.icon;
            return (
              <div
                key={item.step}
                className="relative rounded-2xl border border-slate-800 bg-slate-950/60 p-6"
              >
                <div className="flex items-center justify-between">
                  <span className="font-mono text-xs font-bold text-emerald-400">
                    STEP {item.step}
                  </span>
                  <Icon className="h-5 w-5 text-slate-400" />
                </div>
                <h3 className="mt-4 text-base font-bold text-white">{item.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-slate-400">{item.description}</p>
              </div>
            );
          })}
        </div>
      </section>

      {/* Call-to-Action Section */}
      <section className="rounded-3xl border border-emerald-500/25 bg-gradient-to-r from-emerald-500/10 via-slate-900 to-sky-500/10 px-6 py-10 text-center sm:px-10 sm:py-14">
        <h2 className="text-2xl font-bold text-white sm:text-3xl">
          Ready for the Next Delivery?
        </h2>
        <p className="mx-auto mt-3 max-w-xl text-sm text-slate-300 sm:text-base">
          Explore live matches, ask the AI Match Assistant, and join fans competing on the global
          prediction leaderboard.
        </p>
        <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
          <button
            type="button"
            onClick={() => onNavigate('matches')}
            className="inline-flex items-center gap-2 rounded-xl bg-emerald-500 px-6 py-3 text-sm font-bold text-slate-950 transition hover:bg-emerald-400"
          >
            Explore Matches
            <ArrowRight className="h-4 w-4" />
          </button>
          {!user ? (
            <button
              type="button"
              onClick={() => onNavigate('register')}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-6 py-3 text-sm font-semibold text-white transition hover:border-slate-600 hover:bg-slate-800"
            >
              Join Fan Community
            </button>
          ) : (
            <button
              type="button"
              onClick={() => onNavigate('leaderboard')}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-700 bg-slate-900 px-6 py-3 text-sm font-semibold text-white transition hover:border-slate-600 hover:bg-slate-800"
            >
              View Leaderboard
            </button>
          )}
        </div>
      </section>

      {/* Footer */}
      <footer className="border-t border-slate-800/80 pt-10 text-sm text-slate-400">
        <div className="grid grid-cols-1 gap-8 sm:grid-cols-2 lg:grid-cols-4">
          <div className="sm:col-span-2">
            <div className="flex items-center gap-2.5">
              <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-emerald-500/15 text-emerald-400 ring-1 ring-emerald-500/30">
                <Trophy className="h-4 w-4" />
              </span>
              <span className="text-base font-bold text-white">
                Krikbuzz <span className="text-emerald-400">Live</span>
              </span>
            </div>
            <p className="mt-3 max-w-md text-xs leading-relaxed text-slate-400">
              Real-time cricket match centre powered by Spring Boot, MongoDB, WebSockets, and AI
              match insights.
            </p>
          </div>

          <div>
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-200">
              Navigation
            </h3>
            <ul className="mt-3 space-y-2 text-xs">
              <li>
                <button
                  type="button"
                  onClick={() => onNavigate('home')}
                  className="hover:text-emerald-300"
                >
                  Home
                </button>
              </li>
              <li>
                <button
                  type="button"
                  onClick={() => onNavigate('matches')}
                  className="hover:text-emerald-300"
                >
                  Matches
                </button>
              </li>
              <li>
                <button
                  type="button"
                  onClick={() => onNavigate('leaderboard')}
                  className="hover:text-emerald-300"
                >
                  Leaderboard
                </button>
              </li>
              {!user && (
                <li>
                  <button
                    type="button"
                    onClick={() => onNavigate('login')}
                    className="hover:text-emerald-300"
                  >
                    Sign In
                  </button>
                </li>
              )}
            </ul>
          </div>

          <div>
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-200">
              Features
            </h3>
            <ul className="mt-3 space-y-2 text-xs">
              <li>
                <button
                  type="button"
                  onClick={() => onNavigate('matches')}
                  className="hover:text-emerald-300"
                >
                  Live Match Centre
                </button>
              </li>
              <li>
                <button
                  type="button"
                  onClick={() => onNavigate('matches')}
                  className="hover:text-emerald-300"
                >
                  Ask the Match AI
                </button>
              </li>
              <li>
                <button
                  type="button"
                  onClick={() => onNavigate('matches')}
                  className="hover:text-emerald-300"
                >
                  Fan Predictions &amp; Chat
                </button>
              </li>
              <li>
                <button
                  type="button"
                  onClick={() => onNavigate('leaderboard')}
                  className="hover:text-emerald-300"
                >
                  Global Rankings
                </button>
              </li>
            </ul>
          </div>
        </div>

        <div className="mt-8 border-t border-slate-800/60 pt-6 text-xs text-slate-500">
          &copy; {new Date().getFullYear()} Krikbuzz Live. Real-Time Cricket Match Centre.
        </div>
      </footer>
    </div>
  );
}
