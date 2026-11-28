type Translate = (key: string, params?: Record<string, string | number>) => string;

function sameDay(a: Date, b: Date) {
  return a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate();
}

/** "Bugün 20:00", "Yarın 18:30" or "Cmt 29 Kas · 20:00". */
export function formatKickoff(iso: string, locale: string, t: Translate): string {
  const date = new Date(iso);
  const time = date.toLocaleTimeString(locale, { hour: '2-digit', minute: '2-digit' });
  const today = new Date();
  const tomorrow = new Date();
  tomorrow.setDate(today.getDate() + 1);
  if (sameDay(date, today)) return `${t('common.today')} ${time}`;
  if (sameDay(date, tomorrow)) return `${t('common.tomorrow')} ${time}`;
  const day = date.toLocaleDateString(locale, { weekday: 'short', day: 'numeric', month: 'short' });
  return `${day} · ${time}`;
}

export function formatOdds(odds: number): string {
  return odds.toFixed(2);
}

/** Up to two initials: "Galatasaray" -> "GA", "Real Madrid" -> "RM". */
export function initials(name: string): string {
  const words = name.replace(/[^\p{L}\p{N} ]/gu, ' ').split(/\s+/).filter(Boolean);
  if (words.length === 0) return '?';
  if (words.length === 1) return words[0].slice(0, 2).toUpperCase();
  return (words[0][0] + words[1][0]).toUpperCase();
}

const AVATAR_COLORS = ['#1B6B4A', '#2B6CB0', '#6B4C9A', '#C05621', '#B83280', '#2C7A7B', '#9C4221', '#3C366B'];

/** Stable color per name. */
export function colorFor(name: string): string {
  let hash = 0;
  for (let i = 0; i < name.length; i++) hash = (hash * 31 + name.charCodeAt(i)) | 0;
  return AVATAR_COLORS[Math.abs(hash) % AVATAR_COLORS.length];
}
