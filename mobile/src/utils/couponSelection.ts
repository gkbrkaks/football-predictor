import type { OddsOption } from '../types';
import { displayMarketName } from './oddsLayout';

export function oddsOptionToSelection(
  matchId: number,
  homeTeam: string,
  awayTeam: string,
  option: OddsOption
) {
  const sideLabel =
    option.outcome === 'home'
      ? 'MS 1'
      : option.outcome === 'draw'
        ? 'MS X'
        : option.outcome === 'away'
          ? 'MS 2'
          : option.label;

  return {
    matchId,
    homeTeam,
    awayTeam,
    pick: option.pick ?? undefined,
    selectionKey: option.key,
    marketName: option.marketName,
    bookmaker: option.bookmaker,
    selectionLabel: `${displayMarketName(option.marketName)}: ${sideLabel}`,
    outcome: option.outcome,
    lineValue: option.lineValue ?? undefined,
    odds: option.odds,
  };
}
