import { translate } from '../i18n/LocaleContext';
import { getCurrentLocale } from '../i18n/languages';
import type { OddsMarketGroup, OddsOption } from '../types';

export type MarketFilter = 'all' | 'ms' | 'goals' | 'half' | 'handicap';

export type MarketLayout = 'grid3' | 'grid2' | 'pairs' | 'scores';

export interface DisplayMarket {
  marketName: string;
  displayName: string;
  layout: MarketLayout;
  options: OddsOption[];
  pairs?: OddsPair[];
  /** Correct score: home wins | draws | away wins, each sorted by score. */
  scoreColumns?: OddsOption[][];
}

/** One row of a line market: Alt | Üst for totals, Ev | Deplasman for handicaps. */
export interface OddsPair {
  lineLabel: string;
  left?: OddsOption;
  right?: OddsOption;
}

export function getFilterLabel(filter: MarketFilter): string {
  return translate(`markets.filters.${filter}`);
}

const marketName = (key: string) => translate(`markets.names.${key}`);

export const MARKET_FILTERS: MarketFilter[] = ['all', 'ms', 'goals', 'half', 'handicap'];

/** Translation keys (markets.names.*) of the API-Football markets the game offers (keys are lower case). */
const MARKET_KEYS: Record<string, string> = {
  'home/away': 'drawNoBet',
  'handicap result': 'handicapResult',
  'goal line': 'goalLine',
  'total - home': 'homeOverUnder',
  'total - away': 'awayOverUnder',
  'odd/even': 'oddEven',
  'home odd/even': 'homeOddEven',
  'away odd/even': 'awayOddEven',
  'exact goals number': 'exactGoals',
  'number of goals in match': 'goalRange',
  'home team exact goals number': 'homeExactGoals',
  'away team exact goals number': 'awayExactGoals',
  'clean sheet - home': 'cleanSheetHome',
  'clean sheet - away': 'cleanSheetAway',
  'win to nil': 'winToNil',
  'results/both teams score': 'resultBtts',
  'result/total goals': 'resultOverUnder',
  'total goals/both teams to score': 'overUnderBtts',
  'winning margin': 'winningMargin',
  'first half winner': 'firstHalfWinner',
  'second half winner': 'secondHalfWinner',
  'double chance - first half': 'firstHalfDoubleChance',
  'goals over/under first half': 'firstHalfOverUnder',
  'goal line (1st half)': 'firstHalfGoalLine',
  'goals over/under - second half': 'secondHalfOverUnder',
  'both teams score - first half': 'firstHalfBtts',
  'both teams to score - second half': 'secondHalfBtts',
  'correct score - first half': 'firstHalfCorrectScore',
  'asian handicap first half': 'firstHalfHandicap',
  'handicap result - first half': 'firstHalfHandicapResult',
  'odd/even - first half': 'firstHalfOddEven',
  'odd/even - second half': 'secondHalfOddEven',
  'exact goals number - first half': 'firstHalfExactGoals',
  'second half exact goals number': 'secondHalfExactGoals',
  'rtg_h1': 'firstHalfResultOverUnder',
  'ht/ft double': 'htFt',
  'win both halves': 'winBothHalves',
  'to win either half': 'winEitherHalf',
  'to score in both halves by teams': 'scoreBothHalves',
  'highest scoring half': 'highestScoringHalf',
  'home highest scoring half': 'homeHighestScoringHalf',
  'away highest scoring half': 'awayHighestScoringHalf',
};

/** Half-based markets (first/second half, HT/FT, ...): the "Yarılar" filter. */
function isHalfMarket(n: string): boolean {
  return n.includes('half') || n.includes('ht/ft') || n === 'rtg_h1';
}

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
  if (isHalfMarket(n)) return 'half';
  if (n === 'ml' || n.includes('match result') || n.includes('match winner') || n.includes('1x2') || n.includes('double chance')) {
    return 'ms';
  }
  if (n.includes('handicap') || n.includes('spread') || n === 'home/away') return 'handicap';
  if (
    n.includes('odd/even') ||
    n.includes('clean sheet') ||
    n.includes('win to nil') ||
    n.includes('margin') ||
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

export function displayMarketName(name: string): string {
  const n = normalizeMarket(name);
  if (MARKET_KEYS[n]) return marketName(MARKET_KEYS[n]);
  if (n === 'ml' || n.includes('match result') || n === 'match winner') return marketName('matchWinner');
  if (n === 'double chance') return marketName('doubleChance');
  if (n === 'correct score' || n === 'exact score') return marketName('correctScore');
  if (n.includes('both teams') || n.includes('btts')) return marketName('btts');
  if (n.includes('asian handicap') || n.includes('spread')) return marketName('handicap');
  if (n === 'goals over/under' || n === 'totals') return marketName('overUnder');
  if (n.includes('over') || n.includes('under') || n.includes('total')) {
    if (n.includes('first') || n.includes('1st') || n.includes('half')) {
      return marketName('firstHalfOverUnder');
    }
    if (n.includes('home')) return marketName('homeOverUnder');
    if (n.includes('away')) return marketName('awayOverUnder');
    return marketName('overUnder');
  }
  return name;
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

const SCORE = /^(\d+)-(\d+)$/;

function isScoreOutcome(outcome: string): boolean {
  return SCORE.test(outcome);
}

function detectLayout(marketName: string, options: OddsOption[]): MarketLayout {
  const outcomes = new Set(options.map((o) => o.outcome));
  const n = normalizeMarket(marketName);

  if (options.length > 0 && options.every((o) => isScoreOutcome(o.outcome))) return 'scores';
  if (outcomes.has('over') && outcomes.has('under')) return 'pairs';
  if (outcomes.has('home') && outcomes.has('draw') && outcomes.has('away')) return 'grid3';
  if (
    options.length <= 2 &&
    (n.includes('both teams') || n.includes('btts') || (outcomes.has('yes') && outcomes.has('no')))
  ) {
    return 'grid2';
  }
  if (options.length === 2 || options.length === 4) return 'grid2';
  if (options.length <= 3) return 'grid3';
  // rows of two only make sense for line markets (over/under, home/away handicaps);
  // anything else goes to a grid so that no option can end up hidden
  const lineMarket = options.every(
    (o) => o.lineValue != null && ['over', 'under', 'home', 'away'].includes(o.outcome)
  );
  return lineMarket ? 'pairs' : 'grid3';
}

function buildScoreColumns(options: OddsOption[]): OddsOption[][] {
  const parsed = options.map((o) => {
    const m = o.outcome.match(SCORE)!;
    return { o, h: Number(m[1]), a: Number(m[2]) };
  });
  const byScore = (x: { h: number; a: number }, y: { h: number; a: number }) =>
    x.h + x.a - (y.h + y.a) || x.h - y.h || x.a - y.a;
  return [
    parsed.filter((p) => p.h > p.a).sort(byScore).map((p) => p.o),
    parsed.filter((p) => p.h === p.a).sort(byScore).map((p) => p.o),
    parsed.filter((p) => p.h < p.a).sort((x, y) => x.h + x.a - (y.h + y.a) || x.a - y.a || x.h - y.h).map((p) => p.o),
  ];
}

function formatLine(value?: string | null): string {
  if (!value) return '';
  return value.replace('.', ',');
}

function lineNumber(value?: string | null): number {
  const n = Number((value ?? '').replace(',', '.'));
  return Number.isFinite(n) ? n : 0;
}

/** Handicap line of the away side: the stored line is always the home team's. */
function awayLine(value?: string | null): string {
  const n = -lineNumber(value);
  return (n > 0 ? '+' : '') + formatLine(String(n === 0 ? 0 : n));
}

function signedLine(value?: string | null): string {
  const n = lineNumber(value);
  return (n > 0 ? '+' : '') + formatLine(String(n));
}

function buildPairs(options: OddsOption[]): OddsPair[] {
  const lines = new Map<string, OddsPair>();

  for (const option of options) {
    const line = formatLine(option.lineValue) || '—';
    const entry = lines.get(line) ?? { lineLabel: line };

    // under / home on the left, over / away on the right
    if (option.outcome === 'under' || option.outcome === 'home') {
      entry.left = option;
    } else if (option.outcome === 'over' || option.outcome === 'away') {
      entry.right = option;
    }

    lines.set(line, entry);
  }

  return Array.from(lines.values()).sort(
    (a, b) => lineNumber(a.left?.lineValue ?? a.right?.lineValue) - lineNumber(b.left?.lineValue ?? b.right?.lineValue)
  );
}

/** Server labels are Turkish ("2,5 Üst & KG Var", "1. Yarı", "3 gol"): swap the words for the app language. */
const LABEL_WORDS: [RegExp, string][] = [
  [/KG Var/g, 'bttsYes'],
  [/KG Yok/g, 'bttsNo'],
  [/Gollü beraberlik/g, 'scoreDraw'],
  [/0-0 beraberlik/g, 'noScoreDraw'],
  [/1\. Yarı/g, 'firstHalf'],
  [/2\. Yarı/g, 'secondHalf'],
  [/Üst/g, 'over'],
  [/\bAlt\b/g, 'under'],
  [/\bEvet\b/g, 'yes'],
  [/Hayır/g, 'no'],
  [/\bTek\b/g, 'odd'],
  [/Çift/g, 'even'],
  [/Eşit/g, 'equal'],
  [/ gol\b/g, 'goalsSuffix'],
  [/ fark\b/g, 'marginSuffix'],
];

function localizeProviderLabel(label: string): string {
  if (getCurrentLocale() === 'tr') return label;
  return LABEL_WORDS.reduce((text, [pattern, key]) => text.replace(pattern, translate(`markets.short.${key}`)), label);
}

export function shortOutcomeLabel(marketName: string, option: OddsOption): string {
  const n = normalizeMarket(marketName);
  if (n === 'ml' || n.includes('match result') || n.includes('1x2')) {
    const ft = translate('markets.short.fullTime');
    if (option.outcome === 'home') return `${ft} 1`;
    if (option.outcome === 'draw') return `${ft} X`;
    if (option.outcome === 'away') return `${ft} 2`;
  }
  if (n.includes('both teams') || n.includes('btts')) {
    if (option.outcome === 'yes') return translate('markets.short.bttsYes');
    if (option.outcome === 'no') return translate('markets.short.bttsNo');
  }
  if (option.outcome === 'over') return `${formatLine(option.lineValue)} ${translate('markets.short.over')}`;
  if (option.outcome === 'under') return `${formatLine(option.lineValue)} ${translate('markets.short.under')}`;
  if (option.outcome === '1x') return '1X';
  if (option.outcome === '12') return '12';
  if (option.outcome === 'x2') return 'X2';
  if (option.lineValue && !/^\d+-\d+$/.test(option.lineValue)) {
    // handicap: each side shows its own line (home -1,5 / away +1,5)
    if (option.outcome === 'home') return `1 (${signedLine(option.lineValue)})`;
    if (option.outcome === 'away') return `2 (${awayLine(option.lineValue)})`;
    if (option.outcome === 'draw') return `X (${signedLine(option.lineValue)})`;
  }
  if (option.outcome === 'home') return '1';
  if (option.outcome === 'away') return '2';
  if (option.outcome === 'draw') return 'X';
  if (/^\d+-\d+$/.test(option.outcome)) return option.outcome;
  // provider labels look like "Evet @ 1.72": never repeat the price next to the price
  return localizeProviderLabel(option.label.replace(/\s*@\s*[\d.]+$/, ''));
}

/**
 * Most played markets first; everything else keeps the provider's order after them.
 * Names are lower case; Odds-API.io aliases sit next to their API-Football equivalents.
 */
const MARKET_PRIORITY: string[][] = [
  ['match winner', 'ml', '1x2', 'match result', 'full time result'],
  ['goals over/under', 'totals'],
  ['both teams score', 'both teams to score', 'btts'],
  ['ht/ft double'],
  ['double chance'],
  ['first half winner'],
  ['exact score', 'correct score'],
  ['goals over/under first half'],
  ['results/both teams score'],
  ['result/total goals'],
  ['total goals/both teams to score'],
  ['asian handicap', 'spread'],
  ['handicap result'],
  ['home/away'],
  ['total - home'],
  ['total - away'],
  ['exact goals number'],
  ['odd/even'],
];

function marketRank(marketName: string): number {
  const n = normalizeMarket(marketName);
  const i = MARKET_PRIORITY.findIndex((names) => names.includes(n));
  return i < 0 ? MARKET_PRIORITY.length : i;
}

export function sortMarketsByPopularity<T extends { marketName: string }>(markets: T[]): T[] {
  return markets
    .map((m, index) => ({ m, index, rank: marketRank(m.marketName) }))
    .sort((a, b) => a.rank - b.rank || a.index - b.index)
    .map((x) => x.m);
}

export function prepareDisplayMarkets(markets: OddsMarketGroup[]): DisplayMarket[] {
  return sortMarketsByPopularity(markets).map((market) => {
    const options = pickBestOptions(market.options);
    const layout = detectLayout(market.marketName, options);

    return {
      marketName: market.marketName,
      displayName: displayMarketName(market.marketName),
      layout,
      options,
      pairs: layout === 'pairs' ? buildPairs(options) : undefined,
      scoreColumns: layout === 'scores' ? buildScoreColumns(options) : undefined,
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
  const order = ['home', 'draw', 'away', 'yes', 'no', 'over', 'under', 'odd', 'even', 'first', 'second', 'equal'];
  const rank = (o: OddsOption) => {
    const i = order.indexOf(o.outcome);
    return i < 0 ? order.length : i;
  };
  // HT/FT: rows by half-time result, columns by full-time result (1/1 1/X 1/2, X/1 ...)
  const results = ['home', 'draw', 'away'];
  const htFt = (o: OddsOption) => {
    const [ht, ft] = o.outcome.split('/');
    return results.indexOf(ht) * 3 + results.indexOf(ft);
  };
  if (options.every((o) => /^(home|draw|away)\/(home|draw|away)$/.test(o.outcome))) {
    return [...options].sort((a, b) => htFt(a) - htFt(b));
  }
  // handicap results come in rows per line: 1 (-1) | X (-1) | 2 (+1)
  const byLine = options.every((o) => o.lineValue != null && !/^\d+-\d+$/.test(o.lineValue));
  return [...options].sort(
    (a, b) => (byLine ? lineNumber(a.lineValue) - lineNumber(b.lineValue) : 0) || rank(a) - rank(b)
  );
}
