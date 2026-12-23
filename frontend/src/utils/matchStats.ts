import type { BatsmanStats, BowlerStats, Delivery, Match } from '../types/match';

export interface InningsSummary {
  innings: number;
  battingTeam: string;
  bowlingTeam: string;
  batsmen: BatsmanStats[];
  bowlers: BowlerStats[];
  currentBowler: BowlerStats | null;
  recentDeliveries: Delivery[];
}

export function deriveInningsSummary(match: Match, deliveries: Delivery[]): InningsSummary {
  const inningsDeliveries = deliveries.filter((d) => d.innings === match.currentInnings);
  const activeInnings =
    inningsDeliveries.length > 0
      ? match.currentInnings
      : deliveries.length > 0
        ? deliveries[deliveries.length - 1].innings
        : match.currentInnings;

  const scoped =
    inningsDeliveries.length > 0
      ? inningsDeliveries
      : deliveries.filter((d) => d.innings === activeInnings);

  const battingTeamA = activeInnings % 2 === 1;
  const battingTeam = battingTeamA ? match.teamA : match.teamB;
  const bowlingTeam = battingTeamA ? match.teamB : match.teamA;

  if (scoped.length === 0) {
    return {
      innings: activeInnings,
      battingTeam,
      bowlingTeam,
      batsmen: [],
      bowlers: [],
      currentBowler: null,
      recentDeliveries: [],
    };
  }

  const latestDelivery = scoped[scoped.length - 1];

  // Batting aggregation in order of appearance
  const batsmanMap = new Map<string, BatsmanStats>();
  for (const d of scoped) {
    let entry = batsmanMap.get(d.batsman);
    if (!entry) {
      entry = {
        name: d.batsman,
        runs: 0,
        ballsFaced: 0,
        fours: 0,
        sixes: 0,
        strikeRate: 0,
        isOut: false,
        wicketType: null,
        isCurrent: false,
      };
      batsmanMap.set(d.batsman, entry);
    }

    entry.runs += d.runsScored;
    if (d.extraType !== 'WIDE') {
      entry.ballsFaced += 1;
    }
    if (d.runsScored === 4) {
      entry.fours += 1;
    } else if (d.runsScored === 6) {
      entry.sixes += 1;
    }
    if (d.isWicket) {
      entry.isOut = true;
      entry.wicketType = d.wicketType;
    }
    entry.strikeRate = entry.ballsFaced > 0 ? (entry.runs / entry.ballsFaced) * 100 : 0;
  }

  const batsmen = Array.from(batsmanMap.values()).map((b) => ({
    ...b,
    isCurrent: !b.isOut && b.name === latestDelivery.batsman,
  }));

  // Bowling aggregation + maiden over tracking
  interface BowlerAccumulator {
    name: string;
    legalBalls: number;
    runsConceded: number;
    wickets: number;
    oversMap: Map<number, { legalBalls: number; runsConceded: number }>;
  }

  const bowlerMap = new Map<string, BowlerAccumulator>();
  for (const d of scoped) {
    let acc = bowlerMap.get(d.bowler);
    if (!acc) {
      acc = {
        name: d.bowler,
        legalBalls: 0,
        runsConceded: 0,
        wickets: 0,
        oversMap: new Map(),
      };
      bowlerMap.set(d.bowler, acc);
    }

    const isLegal = d.extraType === 'NONE' || d.extraType === 'BYE' || d.extraType === 'LEG_BYE';
    const bowlerRuns =
      d.runsScored + (d.extraType === 'WIDE' || d.extraType === 'NO_BALL' ? d.extras : 0);

    if (isLegal) {
      acc.legalBalls += 1;
    }
    acc.runsConceded += bowlerRuns;
    if (d.isWicket && d.wicketType !== 'RUN_OUT') {
      acc.wickets += 1;
    }

    const overStat = acc.oversMap.get(d.overNumber) ?? { legalBalls: 0, runsConceded: 0 };
    if (isLegal) {
      overStat.legalBalls += 1;
    }
    overStat.runsConceded += bowlerRuns;
    acc.oversMap.set(d.overNumber, overStat);
  }

  const bowlers: BowlerStats[] = Array.from(bowlerMap.values()).map((acc) => {
    let maidens = 0;
    for (const over of acc.oversMap.values()) {
      if (over.legalBalls === 6 && over.runsConceded === 0) {
        maidens += 1;
      }
    }
    const completedOvers = Math.floor(acc.legalBalls / 6);
    const ballsInOver = acc.legalBalls % 6;
    const overs = `${completedOvers}.${ballsInOver}`;
    const economy = acc.legalBalls > 0 ? acc.runsConceded / (acc.legalBalls / 6) : 0;

    return {
      name: acc.name,
      overs,
      maidens,
      runsConceded: acc.runsConceded,
      wickets: acc.wickets,
      economy,
      isCurrent: acc.name === latestDelivery.bowler,
    };
  });

  const currentBowler = bowlers.find((b) => b.isCurrent) ?? null;
  const recentDeliveries = [...scoped].slice(-6).reverse();

  return {
    innings: activeInnings,
    battingTeam,
    bowlingTeam,
    batsmen,
    bowlers,
    currentBowler,
    recentDeliveries,
  };
}
