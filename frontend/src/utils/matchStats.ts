import type { BatsmanStats, BowlerStats, Delivery, Match } from '../types/match';

export interface FallOfWicket {
  score: number;
  wicketNumber: number;
  batsman: string;
  overLabel: string;
}

export interface ExtrasBreakdown {
  total: number;
  wides: number;
  noBalls: number;
  byes: number;
  legByes: number;
}

export interface InningsSummary {
  innings: number;
  availableInnings: number[];
  battingTeam: string;
  bowlingTeam: string;
  batsmen: BatsmanStats[];
  bowlers: BowlerStats[];
  currentBowler: BowlerStats | null;
  recentDeliveries: Delivery[];
  totalRuns: number;
  totalWickets: number;
  totalOvers: string;
  extras: ExtrasBreakdown;
  yetToBat: string[];
  fallOfWickets: FallOfWicket[];
}

const BUILT_IN_ROLES: Record<string, { captain: string; wicketkeeper: string }> = {
  india: { captain: 'Rohit Sharma', wicketkeeper: 'Rishabh Pant' },
  australia: { captain: 'Pat Cummins', wicketkeeper: 'Josh Inglis' },
};

export function getPlayerRoleSuffix(teamName: string, playerName: string): string {
  const roles = BUILT_IN_ROLES[teamName.trim().toLowerCase()];
  if (!roles) {
    return '';
  }
  const normalized = playerName.trim().toLowerCase();
  const tags: string[] = [];
  if (roles.captain.toLowerCase() === normalized) {
    tags.push('(C)');
  }
  if (roles.wicketkeeper.toLowerCase() === normalized) {
    tags.push('(Wk)');
  }
  return tags.length > 0 ? ` ${tags.join(' ')}` : '';
}

const BUILT_IN_LINEUPS: Record<string, string[]> = {
  india: [
    'Rohit Sharma',
    'Shubman Gill',
    'Virat Kohli',
    'Suryakumar Yadav',
    'Rishabh Pant',
    'Hardik Pandya',
    'Ravindra Jadeja',
    'Axar Patel',
    'Kuldeep Yadav',
    'Jasprit Bumrah',
    'Mohammed Siraj',
  ],
  australia: [
    'Travis Head',
    'Mitchell Marsh',
    'Steve Smith',
    'Glenn Maxwell',
    'Marcus Stoinis',
    'Josh Inglis',
    'Tim David',
    'Pat Cummins',
    'Mitchell Starc',
    'Adam Zampa',
    'Josh Hazlewood',
  ],
};

function createEmptyBatter(name: string): BatsmanStats {
  return {
    name,
    runs: 0,
    ballsFaced: 0,
    fours: 0,
    sixes: 0,
    strikeRate: 0,
    isOut: false,
    wicketType: null,
    dismissalText: null,
    isCurrent: false,
    isNonStriker: false,
  };
}

function formatDismissal(wicketType: string | null, bowler: string): string {
  const type = (wicketType ?? 'WICKET').toUpperCase();
  if (type === 'RUN_OUT') {
    return 'run out';
  }
  if (type === 'BOWLED') {
    return `b ${bowler}`;
  }
  if (type === 'LBW') {
    return `lbw b ${bowler}`;
  }
  if (type === 'CAUGHT') {
    return `c & b / caught b ${bowler}`;
  }
  if (type === 'STUMPED') {
    return `st b ${bowler}`;
  }
  return `${type.toLowerCase()} b ${bowler}`;
}

export function deriveInningsSummary(
  match: Match,
  deliveries: Delivery[],
  selectedInnings?: number,
): InningsSummary {
  const availableInnings = Array.from(new Set(deliveries.map((d) => d.innings))).sort(
    (a, b) => a - b,
  );
  const preferredInnings = selectedInnings ?? match.currentInnings;
  const inningsDeliveries = deliveries.filter((d) => d.innings === preferredInnings);
  const activeInnings =
    inningsDeliveries.length > 0
      ? preferredInnings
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
      availableInnings,
      battingTeam,
      bowlingTeam,
      batsmen: [],
      bowlers: [],
      currentBowler: null,
      recentDeliveries: [],
      totalRuns: 0,
      totalWickets: 0,
      totalOvers: '0.0',
      extras: { total: 0, wides: 0, noBalls: 0, byes: 0, legByes: 0 },
      yetToBat: [],
      fallOfWickets: [],
    };
  }

  const latestDelivery = scoped[scoped.length - 1];

  // Batting aggregation + extras + fall of wickets in order of appearance
  const batsmanMap = new Map<string, BatsmanStats>();
  const fallOfWickets: FallOfWicket[] = [];
  const extras: ExtrasBreakdown = { total: 0, wides: 0, noBalls: 0, byes: 0, legByes: 0 };
  let runningRuns = 0;
  let runningWickets = 0;
  let runningLegalBalls = 0;

  for (const d of scoped) {
    let strikerEntry = batsmanMap.get(d.batsman);
    if (!strikerEntry) {
      strikerEntry = createEmptyBatter(d.batsman);
      batsmanMap.set(d.batsman, strikerEntry);
    }

    if (d.nonStriker && !batsmanMap.has(d.nonStriker)) {
      batsmanMap.set(d.nonStriker, createEmptyBatter(d.nonStriker));
    }

    const isLegal = d.extraType === 'NONE' || d.extraType === 'BYE' || d.extraType === 'LEG_BYE';
    if (isLegal) {
      runningLegalBalls += 1;
    }

    runningRuns += d.runsScored + d.extras;
    extras.total += d.extras;
    if (d.extraType === 'WIDE') extras.wides += d.extras;
    else if (d.extraType === 'NO_BALL') extras.noBalls += d.extras;
    else if (d.extraType === 'BYE') extras.byes += d.extras;
    else if (d.extraType === 'LEG_BYE') extras.legByes += d.extras;

    strikerEntry.runs += d.runsScored;
    if (d.extraType !== 'WIDE') {
      strikerEntry.ballsFaced += 1;
    }
    if (d.runsScored === 4) {
      strikerEntry.fours += 1;
    } else if (d.runsScored === 6) {
      strikerEntry.sixes += 1;
    }
    strikerEntry.strikeRate =
      strikerEntry.ballsFaced > 0 ? (strikerEntry.runs / strikerEntry.ballsFaced) * 100 : 0;

    if (d.isWicket) {
      runningWickets += 1;
      const dismissedName = d.dismissedBatsman || d.batsman;
      const dismissedEntry = batsmanMap.get(dismissedName) ?? strikerEntry;
      dismissedEntry.isOut = true;
      dismissedEntry.wicketType = d.wicketType;
      dismissedEntry.dismissalText = formatDismissal(d.wicketType, d.bowler);

      const ovCompleted = Math.floor(runningLegalBalls / 6);
      const ovBalls = runningLegalBalls % 6;
      fallOfWickets.push({
        score: runningRuns,
        wicketNumber: runningWickets,
        batsman: dismissedName,
        overLabel: `${ovCompleted}.${ovBalls} ov`,
      });
    }
  }

  const isMatchActiveInnings =
    match.status !== 'COMPLETED' && match.currentInnings === activeInnings;

  if (isMatchActiveInnings) {
    if (match.currentStriker && !batsmanMap.has(match.currentStriker)) {
      batsmanMap.set(match.currentStriker, createEmptyBatter(match.currentStriker));
    }
    if (match.currentNonStriker && !batsmanMap.has(match.currentNonStriker)) {
      batsmanMap.set(match.currentNonStriker, createEmptyBatter(match.currentNonStriker));
    }
  }

  const strikerName =
    isMatchActiveInnings && match.currentStriker
      ? match.currentStriker
      : latestDelivery.batsman;
  const nonStrikerName =
    isMatchActiveInnings && match.currentNonStriker
      ? match.currentNonStriker
      : latestDelivery.nonStriker;

  const batsmen = Array.from(batsmanMap.values()).map((b) => ({
    ...b,
    isCurrent: !b.isOut && b.name === strikerName,
    isNonStriker: !b.isOut && nonStrikerName !== null && b.name === nonStrikerName,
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
    const activeBowlerName =
      isMatchActiveInnings && match.currentBowler
        ? match.currentBowler
        : latestDelivery.bowler;

    return {
      name: acc.name,
      overs,
      legalBalls: acc.legalBalls,
      maidens,
      runsConceded: acc.runsConceded,
      wickets: acc.wickets,
      economy,
      isCurrent: acc.name === activeBowlerName,
    };
  });

  const currentBowler = bowlers.find((b) => b.isCurrent) ?? null;
  const recentDeliveries = [...scoped].slice(-6).reverse();
  const totalOversCompleted = Math.floor(runningLegalBalls / 6);
  const totalOversBalls = runningLegalBalls % 6;
  const totalOvers =
    totalOversBalls === 0 ? `${totalOversCompleted}` : `${totalOversCompleted}.${totalOversBalls}`;

  const configuredRoster = battingTeamA ? match.teamAPlayers ?? [] : match.teamBPlayers ?? [];
  const roster =
    configuredRoster.length > 0
      ? configuredRoster
      : BUILT_IN_LINEUPS[battingTeam.trim().toLowerCase()] ?? [];
  const yetToBat = roster.filter(
    (player) => !Array.from(batsmanMap.keys()).some((b) => b.toLowerCase() === player.toLowerCase()),
  );

  return {
    innings: activeInnings,
    availableInnings,
    battingTeam,
    bowlingTeam,
    batsmen,
    bowlers,
    currentBowler,
    recentDeliveries,
    totalRuns: runningRuns,
    totalWickets: runningWickets,
    totalOvers,
    extras,
    yetToBat,
    fallOfWickets,
  };
}

export interface MatchPerformerHighlight {
  label: string;
  name: string;
  team: string;
  statLine: string;
}

export function deriveAllInningsSummaries(match: Match, deliveries: Delivery[]): InningsSummary[] {
  const inningsNumbers = Array.from(new Set(deliveries.map((d) => d.innings))).sort((a, b) => a - b);
  return inningsNumbers.map((inn) => deriveInningsSummary(match, deliveries, inn));
}

export function deriveTopPerformer(
  match: Match,
  summaries: InningsSummary[],
): MatchPerformerHighlight | null {
  let bestBowler: { name: string; team: string; wickets: number; runs: number; overs: string } | null =
    null;
  let bestBatter: { name: string; team: string; runs: number; balls: number } | null = null;

  for (const s of summaries) {
    for (const b of s.bowlers) {
      if (
        !bestBowler ||
        b.wickets > bestBowler.wickets ||
        (b.wickets === bestBowler.wickets && b.runsConceded < bestBowler.runs)
      ) {
        bestBowler = {
          name: b.name,
          team: s.bowlingTeam,
          wickets: b.wickets,
          runs: b.runsConceded,
          overs: b.overs,
        };
      }
    }
    for (const bat of s.batsmen) {
      if (
        !bestBatter ||
        bat.runs > bestBatter.runs ||
        (bat.runs === bestBatter.runs && bat.ballsFaced < bestBatter.balls)
      ) {
        bestBatter = {
          name: bat.name,
          team: s.battingTeam,
          runs: bat.runs,
          balls: bat.ballsFaced,
        };
      }
    }
  }

  if (bestBowler && (bestBowler.wickets >= 3 || !bestBatter || bestBowler.wickets * 20 >= bestBatter.runs)) {
    return {
      label: match.status === 'COMPLETED' ? 'Player of the Match' : 'Top Performer',
      name: bestBowler.name,
      team: bestBowler.team,
      statLine: `${bestBowler.wickets}/${bestBowler.runs} (${bestBowler.overs})`,
    };
  }

  if (bestBatter) {
    return {
      label: match.status === 'COMPLETED' ? 'Player of the Match' : 'Top Performer',
      name: bestBatter.name,
      team: bestBatter.team,
      statLine: `${bestBatter.runs} (${bestBatter.balls})`,
    };
  }

  return null;
}
