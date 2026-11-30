import type { LeagueType } from '../types';

/** The global league is stored as "Global League"; show it in the app language instead. */
export function leagueDisplayName(
  name: string | null | undefined,
  type: LeagueType | null | undefined,
  t: (key: string) => string
): string {
  if (type === 'GLOBAL') return t('common.globalLeague');
  return name ?? '';
}
