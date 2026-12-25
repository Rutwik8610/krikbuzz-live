import type { Delivery, Match } from '../types/match';

const PREFS_STORAGE_KEY = 'krikbuzz_wicket_alerts_v1';
const notifiedDeliveries = new Set<string>();

export type BrowserNotificationPermission = NotificationPermission | 'unsupported';

export function isNotificationSupported(): boolean {
  return typeof window !== 'undefined' && 'Notification' in window;
}

export function getNotificationPermission(): BrowserNotificationPermission {
  if (!isNotificationSupported()) {
    return 'unsupported';
  }
  return Notification.permission;
}

export async function requestNotificationPermission(): Promise<BrowserNotificationPermission> {
  if (!isNotificationSupported()) {
    return 'unsupported';
  }
  try {
    return await Notification.requestPermission();
  } catch {
    return Notification.permission;
  }
}

function readPrefsMap(): Record<string, boolean> {
  if (typeof window === 'undefined') {
    return {};
  }
  try {
    const raw = window.localStorage.getItem(PREFS_STORAGE_KEY);
    if (!raw) {
      return {};
    }
    const parsed = JSON.parse(raw) as unknown;
    return parsed && typeof parsed === 'object' ? (parsed as Record<string, boolean>) : {};
  } catch {
    return {};
  }
}

export function isMatchWicketAlertEnabled(matchId: string): boolean {
  const prefs = readPrefsMap();
  return prefs[matchId] === true;
}

export function setMatchWicketAlertEnabled(matchId: string, enabled: boolean): void {
  if (typeof window === 'undefined') {
    return;
  }
  const prefs = readPrefsMap();
  if (enabled) {
    prefs[matchId] = true;
  } else {
    delete prefs[matchId];
  }
  try {
    window.localStorage.setItem(PREFS_STORAGE_KEY, JSON.stringify(prefs));
  } catch {
    // Ignore storage quota errors
  }
}

export function sendWicketNotification(match: Match, delivery: Delivery): boolean {
  if (!delivery.isWicket) {
    return false;
  }
  if (!isNotificationSupported() || Notification.permission !== 'granted') {
    return false;
  }
  if (!isMatchWicketAlertEnabled(match.id)) {
    return false;
  }

  const dedupKey = `${match.id}:${delivery.sequenceNumber}`;
  if (notifiedDeliveries.has(dedupKey)) {
    return false;
  }
  notifiedDeliveries.add(dedupKey);

  const dismissed = delivery.dismissedBatsman || delivery.batsman;
  const wicketType = delivery.wicketType ? delivery.wicketType.replace('_', ' ') : 'WICKET';
  const isTeamA = delivery.innings % 2 === 1;
  const score = isTeamA ? match.teamAScore : match.teamBScore;
  const wickets = isTeamA ? match.teamAWickets : match.teamBWickets;
  const overs = isTeamA ? match.teamAOvers : match.teamBOvers;

  try {
    new Notification(`WICKET! ${match.teamA} vs ${match.teamB}`, {
      body: `${dismissed} (${wicketType}) b ${delivery.bowler} • ${score}/${wickets} (${overs} ov)`,
      tag: dedupKey,
    });
    return true;
  } catch {
    return false;
  }
}
