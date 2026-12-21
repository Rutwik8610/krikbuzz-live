import { CalendarClock, Radio, Trophy } from 'lucide-react';

interface DashboardStatsProps {
  totalMatches: number;
  liveMatches: number;
  upcomingMatches: number;
}

export function DashboardStats({
  totalMatches,
  liveMatches,
  upcomingMatches,
}: DashboardStatsProps) {
  const cards = [
    {
      label: 'Total Matches',
      value: totalMatches,
      icon: Trophy,
      accent: 'text-sky-400 bg-sky-500/10 ring-sky-500/20',
    },
    {
      label: 'Live Matches',
      value: liveMatches,
      icon: Radio,
      accent: 'text-emerald-400 bg-emerald-500/10 ring-emerald-500/20',
    },
    {
      label: 'Upcoming Matches',
      value: upcomingMatches,
      icon: CalendarClock,
      accent: 'text-amber-400 bg-amber-500/10 ring-amber-500/20',
    },
  ];

  return (
    <section aria-label="Match overview" className="grid grid-cols-1 gap-4 sm:grid-cols-3">
      {cards.map((card) => {
        const Icon = card.icon;
        return (
          <div
            key={card.label}
            className="flex items-center justify-between rounded-2xl border border-slate-800 bg-slate-900/70 p-5 shadow-sm"
          >
            <div>
              <p className="text-sm font-medium text-slate-400">{card.label}</p>
              <p className="mt-1 text-3xl font-bold tracking-tight text-white">{card.value}</p>
            </div>
            <div className={`flex h-12 w-12 items-center justify-center rounded-xl ring-1 ${card.accent}`}>
              <Icon className="h-6 w-6" />
            </div>
          </div>
        );
      })}
    </section>
  );
}
