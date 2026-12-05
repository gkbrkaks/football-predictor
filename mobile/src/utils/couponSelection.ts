import type { OddsOption } from '../types';
import { displayMarketName, isMatchWinnerMarket, shortOutcomeLabel } from './oddsLayout';

export function oddsOptionToSelection(
  matchId: number,
  homeTeam: string,
  awayTeam: string,
  option: OddsOption
) {
  const matchWinner = isMatchWinnerMarket(option.marketName);
  const sideLabel =
    matchWinner && option.outcome === 'home'
      ? 'MS 1'
      : matchWinner && option.outcome === 'draw'
        ? 'MS X'
        : matchWinner && option.outcome === 'away'
          ? 'MS 2'
          : shortOutcomeLabel(option.marketName, option);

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
