import type { OddsMarketGroup, OddsOption } from '../types';

export type MarketFilter = 'all' | 'ms' | 'goals' | 'handicap';

export type MarketLayout = 'grid3' | 'grid2' | 'pairs';

export interface DisplayMarket {
  marketName: string;
  displayName: string;
  layout: MarketLayout;
  options: OddsOption[];
  pairs?: OddsPair[];
}

export interface OddsPair {
  lineLabel: string;
  under?: OddsOption;
  over?: OddsOption;
}

const FILTER_LABELS: Record<MarketFilter, string> = {
  all: 'Tümü',
  ms: 'MS',
  goals: 'Gol',
  handicap: 'Handikap',
};

export function getFilterLabel(filter: MarketFilter): string {
  return FILTER_LABELS[filter];
}

export const MARKET_FILTERS: MarketFilter[] = ['all', 'ms', 'goals', 'handicap'];

function normalizeMarket(name: string): string {
  return name.toLowerCase();
}

/** 1X2 / match winner market (as opposed to double chance, handicap, ...). */
export function isMatchWinnerMarket(marketName: string): boolean {
  const n = normalizeMarket(marketName);
  return n === 'ml' || n === 'match winner' || n.includes('match result') || n === '1x2' || n === 'full time result';
}

export function marketCategory(marketName: string): MarketFilter {
  const n = normalizeMarket(marketName);
  if (n === 'ml' || n.includes('match result') || n.includes('match winner') || n.includes('1x2') || n.includes('double chance')) {
    return 'ms';
  }
  if (n.includes('handicap') || n.includes('spread')) return 'handicap';
  if (
    n.includes('over') ||
    n.includes('under') ||
    n.includes('total') ||
    n.includes('goal') ||
    n.includes('btts') ||
    n.includes('both teams') ||
    n.includes('correct score') ||
    n.includes('exact score')
  ) {
    return 'goals';
  }
  return 'all';
}

export function displayMarketName(marketName: string): string {
  const n = normalizeMarket(marketName);
  if (n === 'ml' || n.includes('match result') || n === 'match winner') return 'Maç Sonucu';
  if (n === 'double chance') return 'Çifte Şans';
  if (n === 'correct score' || n === 'exact score') return 'Doğru Skor';
  if (n.includes('both teams') || n.includes('btts')) return 'Karşılıklı Gol';
  if (n.includes('asian handicap') || n.includes('spread')) return 'Handikap';
  if (n === 'goals over/under' || n === 'totals') return 'Toplam Gol Alt/Üst';
  if (n.includes('over') || n.includes('under') || n.includes('total')) {
    if (n.includes('first') || n.includes('1st') || n.includes('half')) {
      return 'İlk Yarı Gol Alt/Üst';
    }
    if (n.includes('home')) return 'Ev Sahibi Gol Alt/Üst';
    if (n.includes('away')) return 'Deplasman Gol Alt/Üst';
    return 'Toplam Gol Alt/Üst';
  }
  return marketName;
}

function pickBestOptions(options: OddsOption[]): OddsOption[] {
  const best = new Map<string, OddsOption>();
  for (const option of options) {
    const key = `${option.outcome}|${option.lineValue ?? ''}`;
    const existing = best.get(key);
    if (!existing || option.odds > existing.odds) {
      best.set(key, option);
    }
  }
  return Array.from(best.values());
}

function detectLayout(marketName: string, options: OddsOption[]): MarketLayout {
  const outcomes = new Set(options.map((o) => o.outcome));
  const n = normalizeMarket(marketName);

  if (outcomes.has('over') && outcomes.has('under')) return 'pairs';
  if (outcomes.has('home') && outcomes.has('draw') && outcomes.has('away')) return 'grid3';
  if (n.includes('both teams') || n.includes('btts') || (outcomes.has('yes') && outcomes.has('no'))) {
    return 'grid2';
  }
  if (options.length <= 3) return 'grid3';
  if (options.length === 2) return 'grid2';
  return 'pairs';
}

function formatLine(value?: string | null): string {
  if (!value) return '';
  return value.replace('.', ',');
}

function buildPairs(options: OddsOption[]): OddsPair[] {
  const lines = new Map<string, OddsPair>();

  for (const option of options) {
    const line = formatLine(option.lineValue) || '—';
    const entry = lines.get(line) ?? { lineLabel: line };

    if (option.outcome === 'under') {
      entry.under = option;
    } else if (option.outcome === 'over') {
      entry.over = option;
    }

    lines.set(line, entry);
  }

  return Array.from(lines.values());
}

export function shortOutcomeLabel(marketName: string, option: OddsOption): string {
  const n = normalizeMarket(marketName);
  if (n === 'ml' || n.includes('match result') || n.includes('1x2')) {
    if (option.outcome === 'home') return 'MS 1';
    if (option.outcome === 'draw') return 'MS X';
    if (option.outcome === 'away') return 'MS 2';
  }
  if (n.includes('both teams') || n.includes('btts')) {
    if (option.outcome === 'yes') return 'KG Var';
    if (option.outcome === 'no') return 'KG Yok';
  }
  if (option.outcome === 'over') return `${formatLine(option.lineValue)} Üst`;
  if (option.outcome === 'under') return `${formatLine(option.lineValue)} Alt`;
  if (option.outcome === '1x') return '1X';
  if (option.outcome === '12') return '12';
  if (option.outcome === 'x2') return 'X2';
  const line = option.lineValue && !/^\d+-\d+$/.test(option.lineValue) ? ` (${option.lineValue})` : '';
  if (option.outcome === 'home') return `1${line}`;
  if (option.outcome === 'away') return `2${line}`;
  if (option.outcome === 'draw') return 'X';
  if (/^\d+-\d+$/.test(option.outcome)) return option.outcome;
  // provider labels look like "Evet @ 1.72": never repeat the price next to the price
  return option.label.replace(/\s*@\s*[\d.]+$/, '');
}

export function prepareDisplayMarkets(markets: OddsMarketGroup[]): DisplayMarket[] {
  return markets.map((market) => {
    const options = pickBestOptions(market.options);
    const layout = detectLayout(market.marketName, options);

    return {
      marketName: market.marketName,
      displayName: displayMarketName(market.marketName),
      layout,
      options,
      pairs: layout === 'pairs' ? buildPairs(options) : undefined,
    };
  });
}

export function filterDisplayMarkets(
  markets: DisplayMarket[],
  filter: MarketFilter
): DisplayMarket[] {
  if (filter === 'all') return markets;
  return markets.filter((m) => {
    const cat = marketCategory(m.marketName);
    return cat === filter || (filter === 'goals' && cat === 'all' && m.layout === 'pairs');
  });
}

export function sortOptionsForGrid(marketName: string, options: OddsOption[]): OddsOption[] {
  const order = ['home', 'draw', 'away', 'yes', 'no', 'over', 'under'];
  return [...options].sort(
    (a, b) => order.indexOf(a.outcome) - order.indexOf(b.outcome)
  );
}
