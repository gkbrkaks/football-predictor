import { translate } from '../i18n';

/** Names for bet types that group several provider markets (e.g. "Goal Line" is an over/under too). */
export const MARKET_TYPE_KEYS: Record<string, string> = {
  MATCH_WINNER: 'matchWinner',
  OVER_UNDER: 'overUnder',
  FIRST_HALF_OVER_UNDER: 'firstHalfOverUnder',
  BOTH_TEAMS_SCORE: 'btts',
  CORRECT_SCORE: 'correctScore',
  ASIAN_HANDICAP: 'handicap',
  TOTAL_GOALS: 'exactGoals',
};

export function marketTypeName(type?: string | null): string | null {
  return type && MARKET_TYPE_KEYS[type] ? translate(`markets.names.${MARKET_TYPE_KEYS[type]}`) : null;
}
